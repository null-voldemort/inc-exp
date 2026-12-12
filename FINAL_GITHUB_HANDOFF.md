# Pace IT Ledger Android — Final GitHub Handoff

Comparison source: final web upload `ledger(5).zip` (12 December 2026).

## Final Android pairing

- Uses the final website full logo on the login screen and final emblem as launcher artwork.
- Visible app name: **Pace IT Ledger**.
- Slogan: **Solution for technology.**
- Supports all seven account theme IDs: `light`, `dark`, `cream-blue`, `midnight-blue`, `obsidian-amber`, `mulberry`, and `neumorphic`.
- Saves and reads the account theme through the existing `/auth/preferences` and `/auth/me` endpoints. The app refreshes the account profile when returning to the foreground.
- Preserves the existing application ID `com.aistudio.incomeexpense.qkzmvn` for update compatibility.
- Includes the previously paired native transaction, statement, employee, import, admin, audit, backup, update, and security workflows.

## Source/API comparison

The final `ledger(5).zip` changes the web brand strings, login layout/CSS, and logo assets compared with `ledger(4).zip`. The server API/database/validation/import modules are unchanged from `ledger(4).zip`.

The API checker reports 77 web routes and 77 Android Retrofit/SSE routes, with no missing or extra method/path entries. Route matching does not prove full JSON schema equivalence or live-backend correctness.

The latest web server persists account theme preference changes but does not broadcast a `users` SSE event from `updateUserPreferences()`. Android reloads `/auth/me` on foreground return, so changes made on the web are picked up the next time the user returns to the Android app. An immediate refresh while Android remains open needs the companion server change to broadcast `notify('users')` after preference updates.

## Checks completed in this environment

- API route contract: 77/77.
- Web/Android theme IDs: 7/7.
- Android XML resources: parsed successfully.
- Gradle version catalog TOML and project metadata JSON: parsed successfully.
- GitHub workflow YAML: all 3 files parsed successfully.
- GitHub Actions shell blocks: 26 passed `bash -n`.
- Gradle wrapper JAR SHA-256 matches the pinned workflow value: `b3a875ddc1f044746e1b1a55f645584505f4a10438c1afea9f15e92a7c42ec13`.
- No production signing keystore, `.env`, or `local.properties` is included.

## Build limitation

A local Gradle build was attempted. It stopped before Gradle could start because this environment cannot resolve `services.gradle.org` (`UnknownHostException`). There is also no Android SDK installed here. Therefore this handoff does **not** claim a successful Kotlin compile, JVM test run, Android Lint run, APK/AAB build, or emulator/device test. GitHub Actions is configured to run the real CI checks after push.

## GitHub setup before signed release

Add this repository **variable**:

- `SERVER_BASE_URL` — your production HTTPS origin (for example `https://ledger.example.com`). Do not include a username, password, query, or API secret.

Add these four repository **secrets**:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS` (the guide uses `upload`)
- `ANDROID_KEY_PASSWORD`

**Important:** If an earlier signed version of this app has been distributed, use the exact same signing keystore/certificate. A newly generated key will not update installations signed with the old key. Never upload the keystore or passwords to GitHub source control.

Push the project to GitHub. The `Android CI` workflow runs on pushes and pull requests. When CI is green and the repository variable/secrets are configured, trigger `Release Signed APK & AAB` manually with a new semantic version such as `1.0.1`, or push a tag such as `v1.0.1`. Use a version code higher than the version already installed on your devices.

The release workflow builds, signs, verifies, and publishes the APK/AAB plus `update.json`.
