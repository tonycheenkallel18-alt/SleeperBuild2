package com.sleeperbuild.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * The two values below are filled in automatically by the GitHub build workflow
 * from repository variables SUPABASE_URL and SUPABASE_ANON_KEY.
 * The anon key is designed to be public; NEVER put a service_role key in the app.
 */
object CloudConfig {
    const val PROJECT_URL = "__SUPABASE_URL__"
    const val ANON_KEY = "__SUPABASE_ANON_KEY__"
    val enabled: Boolean
        get() = PROJECT_URL.isNotBlank() && ANON_KEY.isNotBlank() &&
            !PROJECT_URL.startsWith("__") && !ANON_KEY.startsWith("__")
}

private class Http(val code: Int, val body: String) {
    val ok: Boolean get() = code in 200..299
}

class Cloud(context: Context, private val data: AppData) {
    private val prefs = context.applicationContext.getSharedPreferences("sleeper_build_cloud", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var pendingResync = false
    private var conflictStamp = ""
    private var conflictUid = ""

    var email by mutableStateOf<String?>(prefs.getString("email", null))
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set
    var lastSynced by mutableStateOf("")
        private set
    var conflictText by mutableStateOf<String?>(null)
        private set

    val signedIn: Boolean get() = email != null && !prefs.getString("refresh", "").isNullOrEmpty()

    // ---------------- Public actions ----------------

    fun signIn(emailIn: String, password: String) = bg {
        val body = JSONObject().put("email", emailIn.trim()).put("password", password).toString()
        val r = request("POST", "/auth/v1/token?grant_type=password", body, null)
        if (!r.ok) return@bg "Sign in failed: ${errorText(r.body)}"
        if (!saveSession(JSONObject(r.body))) return@bg "Sign in failed."
        main.post { email = prefs.getString("email", null) }
        syncBlocking(null)
    }

    fun signUp(emailIn: String, password: String) = bg {
        val body = JSONObject().put("email", emailIn.trim()).put("password", password).toString()
        val r = request("POST", "/auth/v1/signup", body, null)
        if (!r.ok) return@bg "Sign up failed: ${errorText(r.body)}"
        if (saveSession(JSONObject(r.body))) {
            main.post { email = prefs.getString("email", null) }
            syncBlocking(null)
        } else {
            "Account created. Check your email to confirm it, then sign in."
        }
    }

    fun resetPassword(emailIn: String) = bg {
        request("POST", "/auth/v1/recover", JSONObject().put("email", emailIn.trim()).toString(), null)
        "If that email has an account, a reset link is on its way."
    }

    fun signOut() {
        clearSession()
        message = "Signed out. Your data stays on this phone."
    }

    fun deleteAccount() = bg {
        val token = validToken() ?: return@bg "Please sign in again first."
        val r = request("POST", "/rest/v1/rpc/delete_my_account", "{}", token)
        if (!r.ok) return@bg "Could not delete account: ${errorText(r.body)}"
        clearSession()
        "Your cloud account and cloud data were deleted. Data on this phone was kept."
    }

    fun sync() {
        if (!signedIn) return
        if (busy) { pendingResync = true; return }
        bg { syncBlocking(null) }
    }

    fun resolveConflict(useCloud: Boolean) {
        val text = conflictText
        conflictText = null
        if (useCloud && text != null) {
            message = if (data.replaceFromCloud(text, conflictUid, conflictStamp)) {
                "Downloaded your data from the cloud."
            } else "Cloud data could not be read."
        } else {
            bg { syncBlocking("phone") }
        }
    }

    // ---------------- Internals ----------------

    private fun bg(block: () -> String) {
        if (busy) return
        busy = true
        thread {
            val result = try {
                block()
            } catch (e: Exception) {
                "Couldn't reach the server. Your data is safe on this phone and will sync later."
            }
            main.post {
                message = result
                busy = false
                if (pendingResync) { pendingResync = false; sync() }
            }
        }
    }

    private fun syncBlocking(force: String?): String {
        val token = validToken() ?: return "Session expired. Please sign in again."
        val uid = prefs.getString("uid", "") ?: ""
        val g = request("GET", "/rest/v1/user_data?select=data,updated_at&user_id=eq.$uid", null, token)
        if (!g.ok) return "Sync failed (${g.code}): ${errorText(g.body)}"
        val arr = JSONArray(g.body)
        val remote = if (arr.length() > 0) arr.getJSONObject(0) else null
        val remoteStamp = remote?.optString("updated_at") ?: ""
        val known = data.remoteStamp(uid)
        val dirty = data.isDirty()
        val action = when {
            force == "phone" -> "push"
            remote == null -> "push"
            remoteStamp == known -> if (dirty) "push" else "none"
            !dirty -> "pull"
            else -> "conflict"
        }
        return when (action) {
            "none" -> done("Up to date.")
            "push" -> push(uid, token)
            "pull" -> {
                val text = remote?.optJSONObject("data")?.toString() ?: return "Nothing to download."
                main.post { data.replaceFromCloud(text, uid, remoteStamp) }
                done("Downloaded your data from the cloud.")
            }
            else -> {
                val text = remote?.optJSONObject("data")?.toString() ?: ""
                conflictStamp = remoteStamp
                conflictUid = uid
                main.post { conflictText = text }
                "Both this phone and the cloud have changes. Choose which to keep."
            }
        }
    }

    private fun push(uid: String, token: String): String {
        val counter = data.changeCounter
        val snap = JSONObject(data.snapshotText())
        val body = JSONArray().put(JSONObject().put("user_id", uid).put("data", snap)).toString()
        val r = request(
            "POST", "/rest/v1/user_data?on_conflict=user_id", body, token,
            mapOf("Prefer" to "resolution=merge-duplicates,return=representation")
        )
        if (!r.ok) return "Upload failed (${r.code}): ${errorText(r.body)}"
        val arr = JSONArray(r.body)
        val stamp = if (arr.length() > 0) arr.getJSONObject(0).optString("updated_at") else ""
        data.markSynced(uid, stamp, counter)
        return done("Saved to the cloud.")
    }

    private fun done(msg: String): String {
        val t = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        main.post { lastSynced = t }
        return msg
    }

    private fun saveSession(o: JSONObject): Boolean {
        val access = o.optString("access_token")
        if (access.isEmpty()) return false
        val now = System.currentTimeMillis() / 1000
        val e = prefs.edit()
            .putString("access", access)
            .putString("refresh", o.optString("refresh_token"))
            .putLong("expires", now + o.optLong("expires_in", 3600))
        val user = o.optJSONObject("user")
        if (user != null) {
            e.putString("uid", user.optString("id"))
            e.putString("email", user.optString("email"))
        }
        e.apply()
        return true
    }

    private fun clearSession() {
        prefs.edit().clear().apply()
        main.post { email = null }
    }

    private fun validToken(): String? {
        val now = System.currentTimeMillis() / 1000
        if (prefs.getLong("expires", 0) - 60 > now) return prefs.getString("access", null)
        val refresh = prefs.getString("refresh", null) ?: return null
        val r = request("POST", "/auth/v1/token?grant_type=refresh_token", JSONObject().put("refresh_token", refresh).toString(), null)
        if (!r.ok) {
            if (r.code == 400 || r.code == 401) clearSession()
            return null
        }
        return if (saveSession(JSONObject(r.body))) prefs.getString("access", null) else null
    }

    private fun errorText(body: String): String = try {
        val o = JSONObject(body)
        listOf("error_description", "msg", "message", "error")
            .map { o.optString(it) }.firstOrNull { it.isNotBlank() } ?: body.take(120)
    } catch (e: Exception) {
        body.take(120)
    }

    private fun request(method: String, path: String, body: String?, token: String?, extra: Map<String, String> = emptyMap()): Http {
        val conn = URL(CloudConfig.PROJECT_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("apikey", CloudConfig.ANON_KEY)
            conn.setRequestProperty("Authorization", "Bearer " + (token ?: CloudConfig.ANON_KEY))
            conn.setRequestProperty("Content-Type", "application/json")
            extra.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return Http(code, text)
        } finally {
            conn.disconnect()
        }
    }
}
