package com.sleeperbuild.app

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private val workoutOrder = compareByDescending<Workout> { it.date }.thenByDescending { it.id }

private fun defaultPlan(): Map<String, String> {
    val b = listOf("Oats with milk, banana and nuts", "Eggs on whole-grain toast with fruit", "Greek yogurt with berries and seeds", "Vegetable omelette with toast")
    val l = listOf("Chicken or paneer, rice and vegetables", "Lentil soup with salad and whole-grain bread", "Tuna or chickpea salad bowl", "Grilled chicken wrap with salad")
    val d = listOf("Fish or tofu, vegetables and potatoes", "Chicken stir-fry with vegetables", "Dal, vegetables and one roti", "Egg or paneer curry with salad")
    val s = listOf("Fruit and a handful of nuts", "Greek yogurt", "Boiled eggs", "Roasted chickpeas")
    val m = LinkedHashMap<String, String>()
    DAYS.forEachIndexed { i, day ->
        m["$day|Breakfast"] = b[i % b.size]
        m["$day|Lunch"] = l[i % l.size]
        m["$day|Dinner"] = d[i % d.size]
        m["$day|Snack"] = s[i % s.size]
    }
    return m
}

private fun defaultGroceries(): List<GroceryItem> {
    val now = System.currentTimeMillis()
    return listOf("Oats", "Eggs", "Greek yogurt", "Chicken breast or paneer", "Rice", "Lentils / chickpeas", "Vegetables", "Fruit", "Nuts", "Olive oil")
        .mapIndexed { i, n -> GroceryItem(now + i, n, false) }
}

private fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return (0 until length()).map { f(getJSONObject(it)) }
}

private fun JSONObject.optDoubleOrNull(key: String): Double? =
    if (has(key) && !isNull(key)) getDouble(key) else null

class AppData(private val prefs: SharedPreferences) {
    var workouts by mutableStateOf(listOf<Workout>())
        private set
    var measurements by mutableStateOf(listOf<Measurement>())
        private set
    var foods by mutableStateOf(listOf<FoodEntry>())
        private set
    var plan by mutableStateOf(defaultPlan())
        private set
    var groceries by mutableStateOf(defaultGroceries())
        private set
    var calorieGoal by mutableStateOf(2000)
        private set
    var proteinGoal by mutableStateOf(120)
        private set

    init {
        val raw = prefs.getString("data_v2", null)
        if (raw == null || !applyJson(raw)) migrateLegacy()
    }

    // ---------- Workouts ----------
    fun addWorkout(w: Workout) { workouts = (listOf(w) + workouts).sortedWith(workoutOrder); persist() }
    fun updateWorkout(w: Workout) { workouts = workouts.map { if (it.id == w.id) w else it }.sortedWith(workoutOrder); persist() }
    fun deleteWorkout(id: Long) { workouts = workouts.filter { it.id != id }; persist() }

    // ---------- Measurements ----------
    fun saveMeasurement(m: Measurement) {
        measurements = (measurements.filter { it.date != m.date } + m).sortedBy { it.date }
        persist()
    }
    fun deleteMeasurement(date: String) { measurements = measurements.filter { it.date != date }; persist() }

    // ---------- Nutrition ----------
    fun addFood(f: FoodEntry) { foods = listOf(f) + foods; persist() }
    fun deleteFood(id: Long) { foods = foods.filter { it.id != id }; persist() }
    fun setGoals(calories: Int, protein: Int) { calorieGoal = calories; proteinGoal = protein; persist() }

    // ---------- Meal plan ----------
    fun setPlan(key: String, text: String) { plan = plan + (key to text); persist() }
    fun resetPlan() { plan = defaultPlan(); persist() }

    // ---------- Groceries ----------
    fun addGrocery(name: String) { groceries = groceries + GroceryItem(System.currentTimeMillis(), name, false); persist() }
    fun toggleGrocery(id: Long) { groceries = groceries.map { if (it.id == id) it.copy(checked = !it.checked) else it }; persist() }
    fun deleteGrocery(id: Long) { groceries = groceries.filter { it.id != id }; persist() }
    fun clearChecked() { groceries = groceries.filter { !it.checked }; persist() }

    // ---------- Backup ----------
    fun exportJson(): String = toJson().toString(2)

    fun importJson(text: String): Boolean {
        val ok = applyJson(text)
        if (ok) persist()
        return ok
    }

    // ---------- Cloud sync support ----------
    var changeCounter by mutableStateOf(0)
        private set

    fun isDirty(): Boolean = prefs.getBoolean("dirty", false)
    fun remoteStamp(uid: String): String = prefs.getString("remote_stamp_$uid", "") ?: ""
    fun snapshotText(): String = toJson().toString()

    /** Called after a successful upload. Only clears "dirty" if nothing changed meanwhile. */
    fun markSynced(uid: String, stamp: String, counterAtStart: Int) {
        val e = prefs.edit().putString("remote_stamp_$uid", stamp)
        if (counterAtStart == changeCounter) e.putBoolean("dirty", false)
        e.apply()
    }

    /** Replaces local data with the cloud copy (call on the main thread). */
    fun replaceFromCloud(text: String, uid: String, stamp: String): Boolean {
        val ok = applyJson(text)
        if (ok) {
            prefs.edit().putString("data_v2", toJson().toString())
                .putString("remote_stamp_$uid", stamp).putBoolean("dirty", false).apply()
        }
        return ok
    }

    private fun persist() {
        prefs.edit().putString("data_v2", toJson().toString()).putBoolean("dirty", true).apply()
        changeCounter++
    }

    private fun toJson(): JSONObject = JSONObject().apply {
        put("app", "SleeperBuild")
        put("version", 2)
        put("calorieGoal", calorieGoal)
        put("proteinGoal", proteinGoal)
        put("workouts", JSONArray().also { a ->
            workouts.forEach { w ->
                a.put(JSONObject().apply {
                    put("id", w.id); put("date", w.date); put("type", w.type)
                    put("details", w.details); put("cardio", w.cardio); put("stretching", w.stretching)
                    put("effort", w.effort); put("notes", w.notes)
                    put("exercises", JSONArray().also { ea ->
                        w.exercises.forEach { e ->
                            ea.put(JSONObject().put("name", e.name).put("weight", e.weight).put("sets", e.sets).put("reps", e.reps))
                        }
                    })
                })
            }
        })
        put("measurements", JSONArray().also { a ->
            measurements.forEach { m ->
                a.put(JSONObject().apply {
                    put("date", m.date)
                    if (m.weight != null) put("weight", m.weight)
                    if (m.waist != null) put("waist", m.waist)
                })
            }
        })
        put("foods", JSONArray().also { a ->
            foods.forEach { f ->
                a.put(JSONObject().put("id", f.id).put("date", f.date).put("meal", f.meal)
                    .put("name", f.name).put("calories", f.calories).put("protein", f.protein))
            }
        })
        put("plan", JSONObject().also { p -> plan.forEach { (k, v) -> p.put(k, v) } })
        put("groceries", JSONArray().also { a ->
            groceries.forEach { g -> a.put(JSONObject().put("id", g.id).put("name", g.name).put("checked", g.checked)) }
        })
    }

    private fun applyJson(raw: String): Boolean {
        return try {
            val o = JSONObject(raw)
            if (o.optString("app") != "SleeperBuild") return false
            val w = o.optJSONArray("workouts").mapObjects { j ->
                Workout(
                    id = j.optLong("id"), date = j.optString("date"), type = j.optString("type"),
                    exercises = j.optJSONArray("exercises").mapObjects { e ->
                        ExerciseRow(e.optString("name"), e.optString("weight"), e.optString("sets"), e.optString("reps"))
                    },
                    details = j.optString("details"), cardio = j.optString("cardio"),
                    stretching = j.optString("stretching"), effort = j.optString("effort", "Moderate"),
                    notes = j.optString("notes")
                )
            }.sortedWith(workoutOrder)
            val m = o.optJSONArray("measurements").mapObjects { j ->
                Measurement(j.optString("date"), j.optDoubleOrNull("weight"), j.optDoubleOrNull("waist"))
            }.sortedBy { it.date }
            val f = o.optJSONArray("foods").mapObjects { j ->
                FoodEntry(j.optLong("id"), j.optString("date"), j.optString("meal"), j.optString("name"), j.optInt("calories"), j.optInt("protein"))
            }
            val p: Map<String, String> = o.optJSONObject("plan")?.let { po ->
                po.keys().asSequence().associateWith { k -> po.optString(k) }
            } ?: defaultPlan()
            val g = o.optJSONArray("groceries").mapObjects { j ->
                GroceryItem(j.optLong("id"), j.optString("name"), j.optBoolean("checked"))
            }
            workouts = w
            measurements = m
            foods = f
            plan = p
            groceries = g
            calorieGoal = o.optInt("calorieGoal", 2000)
            proteinGoal = o.optInt("proteinGoal", 120)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Brings over data saved by the 0.1.0 starter app. */
    private fun migrateLegacy() {
        try {
            val arr = JSONArray(prefs.getString("sessions", "[]") ?: "[]")
            val now = System.currentTimeMillis()
            workouts = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Workout(now - i, o.optString("date"), o.optString("workout"), emptyList(),
                    o.optString("details"), o.optString("cardio"), o.optString("stretching"),
                    o.optString("difficulty", "Moderate"), o.optString("notes"))
            }
            val wt = prefs.getString("weight", null)?.toDoubleOrNull()
            val wa = prefs.getString("waist", null)?.toDoubleOrNull()
            if (wt != null || wa != null) measurements = listOf(Measurement(LocalDate.now().toString(), wt, wa))
        } catch (e: Exception) {
            // ignore: start fresh
        }
    }
}
