# Sleeper Build 1.1.0

Local-first Android app for workouts, diet and body progress. Works fully offline; optional cloud accounts and sync (Supabase). No ads or analytics.

## Features
- **Train**: structured exercise rows (weight / sets / reps), "last time" hints, copy last workout, edit & delete, history
- **Diet**: daily calorie & protein log with goal bars, recent-food shortcuts, editable weekly meal plan, grocery checklist with share
- **Progress**: weight & waist logging with charts, last-7-days summary (workouts, lifted volume, average calories/protein)
- **Library**: 34 exercises with form cues, filterable by muscle group; add straight into a workout
- **Settings**: daily reminder notification, JSON backup export / restore
- **Cloud (optional)**: email login, automatic sync across phones, conflict prompt, password reset, in-app account deletion — see `docs/SETUP_BACKEND.md` and `supabase/schema.sql`
- Data from the 0.1.0 starter is migrated automatically

## Build the APK without Android Studio
1. Create a free GitHub repo and upload this folder's contents (keep the hidden `.github` folder).
2. **Actions → Build APK → Run workflow**.
3. Download artifact `SleeperBuild-debug-apk`, unzip, copy `app-debug.apk` to your phone and open it (allow "Install unknown apps").

## Build locally
JDK 17 + Android SDK 35, then `gradle :app:assembleDebug` or open in Android Studio and press Run.
Output: `app/build/outputs/apk/debug/app-debug.apk`

## Notes
- Default meal plan, groceries, and calorie/protein goals are generic examples — edit them. Not medical advice.
- Uninstalling the app deletes its data; export a backup first.
