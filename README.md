# Income & Expense (Native Android Client)

**Income & Expense** is a native Kotlin + Jetpack Compose Android front end for an existing REST and Server-Sent Events (SSE) accounting backend.

## Architecture Overview

- **UI & Navigation:** Single-activity Jetpack Compose application (`MainActivity`) built on Material Design 3 with all six server-synced themes (`light`, `slate`, `warm`, `ocean`, `forest`, `dark`), adaptive `NavigationBar` (`< 600.dp`) / `NavigationRail` (`>= 600.dp`) top-level navigation via type-safe `@Serializable` Navigation Compose routes, and `WindowInsets.safeDrawing` edge-to-edge support.
- **Data & Networking (`core/network`, `data/remote`, `data/repository`):**
  - OkHttp + Retrofit + `kotlinx.serialization` client with runtime configurable server URL (`/api/` normalized automatically; HTTPS enforced in release builds and HTTP permitted in debug builds only).
  - Persistent `pace_it_session` CookieJar encrypted with Android Keystore AES-256-GCM (`KeystoreCookieStore`), automatic `Origin`/`Sec-Fetch-Site` header stripping, persistent `X-Device-Id`, 401 session expiration handling, and 503 Maintenance mode handling.
  - Live foreground-only SSE client (`SseEventManager` -> `/api/events`) with `DefaultLifecycleObserver` start/stop scoping and exponential backoff reconnection.
  - Read-only Room offline fallback cache (`OfflineCacheDatabase`) surfaced with an explicit offline indicator banner and last-sync timestamp. Offline mutation queueing is intentionally disabled for financial integrity.
- **Domain Precision & Rules (`core/money`, `core/time`, `domain/`):**
  - All currency calculations use exact integer paisa (`Long`, `1 BDT = 100 paisa`) via `Money`.
  - All business dates, Sat–Fri weeks, payroll months, and year ranges use `Asia/Dhaka` via `DhakaTime`.
  - Strict role-based authorization (`UserRole`: `admin`, `accountant`, `general_manager`, `ceo`, `cto`, `visitor`, `user`).
- **Security & Self-Updates (`core/security`, `core/update`):**
  - Optional Android `BiometricPrompt` lock and `FLAG_SECURE` screen privacy toggle.
  - GitHub Releases OTA updater (`UpdateRepository` / `UpdateManager` / `UpdateCheckWorker`) using an isolated OkHttp client (no session cookies leaked), SHA-256 verification, and Android signing-certificate verification.

## Server Setup & Configuration

1. Launch **Income & Expense** and enter your backend base URL (e.g., `https://finance.example.com`). The app appends `/api/` automatically and probes `/api/status` and `/api/auth/setup-status`.
2. Release builds require `https://`. Debug builds permit `http://` for local development.
3. If the server has not yet been initialized, the app guides you through first-administrator creation; otherwise sign in with your username and password.

## Build & Verification

### Gradle Properties for OTA Updates & Versioning

Configure GitHub Releases OTA updates at build time via `-P` flags or `gradle.properties`:

```bash
./gradlew :app:assembleRelease \
  -PGITHUB_REPO="your-org/your-android-repo" \
  -PAPP_VERSION_CODE=10001 \
  -PAPP_VERSION_NAME="1.0.1"
```

Expected release asset beside the APK in GitHub Releases (`latest` release): `update.json` matching `UpdateManifest` (`versionCode`, `versionName`, `apkUrl`, `sha256`, `releaseNotes`, `mandatoryUpdate`, `minimumSupportedVersionCode`, `publishedAt`).

### Running Tests, Lint, and R8

```bash
# Run all local JVM & Robolectric unit tests
./gradlew :app:testDebugUnitTest --console=plain

# Run Android Lint checks
./gradlew :app:lintDebug --console=plain

# Verify R8 code shrinking & ProGuard rules on release bytecode
./gradlew :app:minifyReleaseWithR8 --console=plain
```

### Release Signing Environment Variables

Release APKs read keystore configuration from environment variables (do not commit credentials or `local.properties`):
- `KEYSTORE_PATH` (defaults to `my-upload-key.jks` at project root)
- `STORE_PASSWORD`
- `KEY_PASSWORD`
