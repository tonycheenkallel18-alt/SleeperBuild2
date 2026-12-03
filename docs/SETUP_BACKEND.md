# Backend setup (Supabase) — about 15 minutes, works from a phone browser

1. Go to **supabase.com**, sign up, tap **New project**. Pick a name, a strong database password (save it) and the region closest to your users. Wait ~2 minutes.
2. Open **SQL Editor → New query**, paste the full contents of `supabase/schema.sql`, tap **Run**. You should see "Success".
3. **Authentication → Providers → Email** must be on. Under **Authentication → Sign In / Providers** you can turn **Confirm email** off while testing (turn it back ON before selling).
4. **Project Settings → API**: copy the **Project URL** and the **anon public** key.
   NEVER use the `service_role` key in the app.
5. In your GitHub repo: **Settings → Secrets and variables → Actions → Variables tab → New repository variable**. Add:
   - `SUPABASE_URL` = your Project URL
   - `SUPABASE_ANON_KEY` = your anon public key
6. Run **Actions → Build APK → Run workflow**. The new APK has cloud login in **Settings → Cloud account**.

## Selling to different clients
Create one Supabase project (or at least one set of variables) per client brand for full data separation, or one shared project with organisations (`organizations` / `profiles.org_id`) when you build the coach dashboard.

## Making someone a coach or admin
In Supabase **Table Editor → profiles**, set the person's `role` to `coach`. To let a coach see a client's synced data, add a row in `coach_clients` (coach_id, client_id). The coach dashboard that uses this is the next build step.

## Before real customers
- Turn **Confirm email** ON and set up a custom SMTP sender (Supabase's built-in email is rate-limited).
- Set **Authentication → URL Configuration → Site URL** to a page you control (used by password-reset links).
- Publish a privacy policy (see `docs/PRIVACY_POLICY_TEMPLATE.md`) and keep the in-app "Delete my cloud account" option; Google Play requires it.
- Supabase free projects pause after inactivity and have no daily backups; use a paid plan for paying customers.
