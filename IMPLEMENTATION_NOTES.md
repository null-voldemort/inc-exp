# Income & Expense Android update — implementation notes

## Applied changes

- Android launcher/application display name, sign-in wordmark, statement PDF header, CI artifact names, and GitHub release titles now use **Income & Expense**.
- The Android application ID remains `com.aistudio.incomeexpense.qkzmvn` to preserve signed-update compatibility.
- Father Mode has been removed from the Android client: no Android login route, UI entry, dialog, user/session flag, or networking exception remains. The API contract checker deliberately excludes the legacy server route `POST /auth/father-login`. The ordinary employee `fatherName` profile field remains available.
- Added the Android Expense Return income flow: candidate search, original-expense selection, partial-return remaining-balance checks, channel-specific information, and original transaction linking.
- Added Admin Expense Setup management for categories/workflows, areas, resellers, ICT people, supplier companies and inventory products. Workflow definitions can be edited as their server JSON schema.
- Added the global sign-in appearance setting for Admin, with all seven website theme IDs and a system-following option. Personal signed-in theme selection remains separate.
- Added inventory SSE refresh handling and retained the existing authenticated session, encrypted cookie, offline read-only cache, money precision, Dhaka date/time, biometric/privacy, and OTA update architecture.
- Updated the route contract checker and added resolver tests for Expense Return behavior.

## Contract check

Run from the Android project root with the web source available beside it:

```bash
python tools/verify_api_contract.py ../ledger/server/api.ts
```

Result against the supplied web source:

```text
Server routes: 109
Android routes (Retrofit + SSE): 108
Intentionally unsupported: POST /auth/father-login
Route contract check passed.
```

## Verification limitations

- The Android Gradle build and unit tests could not be run in this environment. The wrapper needs Gradle 9.3.1 from `services.gradle.org`, but the environment could not resolve that host (`UnknownHostException`). No APK/AAB has been built or verified here.
- The standalone Kotlin parser check found no syntax/parser diagnostics, but Android/Compose dependencies were unavailable, so this is not a substitute for Gradle compilation or type checking.
- XML resource parsing passed.
- The Admin workflow editor currently edits the complete workflow schema as JSON; it is functional for schema-aware administrators but is not yet the web app's visual workflow-builder experience.
- Device/emulator end-to-end testing, server-connected verification of every newly added flow, lint, and release/R8 checks remain to be run in a Gradle/network-enabled Android environment.
