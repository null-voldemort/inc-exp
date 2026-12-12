# Android Release Readiness

This repository contains a GitHub Actions pipeline for Android CI and signed APK/AAB releases. This checklist is intentionally explicit about checks that must run in GitHub rather than being treated as passed merely because the workflow files exist.

## Source-level checks completed for this handoff

- Android Retrofit/SSE route inventory matches the companion web server: 77 of 77 method/path routes.
- GitHub Actions YAML and shell blocks parse successfully.
- Gradle version catalog TOML parses successfully.
- Gradle wrapper JAR passes ZIP integrity validation and `gradlew` is executable.
- Release Gradle configuration rejects missing, malformed, or non-HTTPS production server endpoints, invalid version codes, and the placeholder GitHub repository identifier.
- Debug builds have a debug-only network security override for local HTTP development; the release build keeps cleartext traffic disabled.
- Release workflow validates semantic version input, Android versionCode bounds, minimum supported version, rejects duplicate manually requested release tags, and enforces monotonic versionCode progression against existing semantic version tags.
- Release build is configured to run `testDebugUnitTest` and `lintRelease` in the same Gradle invocation that creates the signed APK and AAB.
- The release workflow is configured to verify the APK signature, verify the AAB JAR signature, and compare the APK/AAB signer SHA-256 fingerprints.
- PDF statement export now checks row count, transaction identity, date range, transaction types, category totals, exact paisa totals, and balance arithmetic before writing a PDF; its itemized layout uses landscape A4 for clearer numeric columns.
- Invalid Father Mode credentials no longer trigger normal-session expiry handling.
- Father Mode test now uses the actual POST JSON request shape.
- Android 13+ users can explicitly enable background update notifications from Profile settings; manual in-app update checks remain available without notification permission.
- Editing a custom statement range immediately clears the previous range summary to prevent exporting stale figures.
- The broad FileProvider cache root was removed; only explicit app-private file/cache directories remain exposed for vault files, receipts, exports, camera captures, and update APKs. Sensitive app data is excluded from device-transfer backups.

## Required GitHub repository configuration

Set the following repository **Variable** under Settings → Secrets and variables → Actions → Variables:

- `SERVER_BASE_URL`: production HTTPS origin or API base, for example `https://finance.example.com`.

Set the following repository **Secrets** under Settings → Secrets and variables → Actions → Secrets:

- `ANDROID_KEYSTORE_BASE64`: Base64 contents of the production upload keystore.
- `ANDROID_KEYSTORE_PASSWORD`: keystore password.
- `ANDROID_KEY_ALIAS`: key alias (the documented example uses `upload`).
- `ANDROID_KEY_PASSWORD`: private-key password.

Keep an encrypted offline backup of the keystore and passwords. Never commit the production keystore. Every version intended to update an already-installed app must be signed with the same certificate as previous releases.

## Release procedure

1. Push this project to the intended GitHub repository.
2. Configure the repository variable and all four secrets above.
3. Confirm the Android CI workflow succeeds on the repository's default branch.
4. Run **Release Signed APK & AAB** manually with a semantic version such as `1.0.1`, or push a matching `v1.0.1` tag.
5. Confirm the release workflow completes all tests, release lint, APK/AAB signature checks, and publishes APK, AAB, and `update.json` assets.
6. Install the APK on a clean Android 8.0+ device, sign in against the production backend, and exercise login/logout, transactions, employee profiles, finance, statement exports, admin actions, and update installation before distributing it widely.

## Verification boundary

A source audit cannot guarantee zero bugs or prove that every backend-dependent flow works in production. The 77/77 API checker compares HTTP methods and route paths; it is not a full generated schema/type-contract test. The local audit environment does not have `ANDROID_HOME`/`ANDROID_SDK_ROOT` or a cached Gradle 9.3.1 distribution, and the wrapper download fails with `UnknownHostException: services.gradle.org`. Therefore a real Gradle compile, unit/Robolectric test run, Android Lint run, signed APK/AAB build, install test, and live backend smoke test have **not** been completed here. Key Kotlin files received a standalone parser sanity scan with no syntax diagnostics, but this is not a dependency-aware Kotlin type-check. The GitHub workflows are configured to perform the build-time checks when run with the required repository settings.

### Build-tool supply-chain verification

- The Gradle 9.3.1 Wrapper distribution is pinned by SHA-256 in `gradle/wrapper/gradle-wrapper.properties`.
- CI checks the checked-in Wrapper JAR against Gradle's published SHA-256 before invoking the build.
- Wrapper bootstrap jobs pass the same published distribution checksum to `gradle wrapper`.
- The hashes are sourced from Gradle's official release checksum catalogue; they are not calculated from an untrusted download.
