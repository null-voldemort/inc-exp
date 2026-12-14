# Income & Expense (Native Android Client)

**Income & Expense** is a native Kotlin + Jetpack Compose Android client for an existing REST and Server-Sent Events (SSE) accounting backend.

## Architecture Overview

The Android package ID remains `com.aistudio.incomeexpense.qkzmvn` so signed updates can replace earlier installations. The Android display name and statement branding are **Income & Expense**. The application ID is intentionally unchanged for signed-update compatibility.

- **UI & Navigation:** Single-activity Jetpack Compose application (`MainActivity`) built on Material Design 3 with the seven account-synced website themes (`light`, `dark`, `cream-blue`, `midnight-blue`, `obsidian-amber`, `mulberry`, `neumorphic`), using native raised/pressed clay surfaces, adaptive `NavigationBar` (`< 600.dp`) / `NavigationRail` (`>= 600.dp`) top-level navigation via type-safe `@Serializable` Navigation Compose routes, and `WindowInsets.safeDrawing` edge-to-edge support.
- **Data & Networking (`core/network`, `data/remote`, `data/repository`):**
  - OkHttp + Retrofit + `kotlinx.serialization` client with fixed server URL compiled into the APK from the `SERVER_BASE_URL` Gradle property (`/api/` normalized automatically; HTTPS enforced in release builds and HTTP permitted in debug builds only). The app has no end-user server setup or server-switch UI.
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

The server endpoint is injected at build time. Users do not enter, see, or change the server URL in the app.

For GitHub Actions release builds, add a **repository variable** named `SERVER_BASE_URL` under **Settings → Secrets and variables → Actions → Variables**. Set its value to the HTTPS origin or API base (for example, `https://finance.example.com`). The build normalizes it to `/api/` automatically. The release workflow fails before building if this variable is missing or does not use HTTPS.

For local builds, pass `-PSERVER_BASE_URL="https://finance.example.com"`. Debug builds may use an HTTP URL for local development; release builds require HTTPS.

The root `.env.example` is included as the safe defaults template for the Google Secrets Gradle Plugin. The current Android build does not require any values from it, and GitHub Actions does not load it. Do not put signing credentials or production secrets in this file. GitHub build configuration belongs in repository Variables and Secrets; see [GITHUB_RELEASE.md](GITHUB_RELEASE.md).

The URL is present in the APK and can be extracted by someone inspecting the application package. It must not contain credentials or API secrets. Keep private credentials on the backend.

## Build & Verification

### Gradle Properties for OTA Updates & Versioning

Configure GitHub Releases OTA updates at build time via `-P` flags or `gradle.properties`:

```bash
./gradlew :app:assembleRelease \
  -PSERVER_BASE_URL="https://finance.example.com" \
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

For local release builds, supply the signing variables below (never commit the keystore, passwords, or `local.properties`). For GitHub releases, use the four repository secrets documented in `GITHUB_RELEASE.md`:
- `KEYSTORE_PATH` (defaults to `my-upload-key.jks` at project root)
- `STORE_PASSWORD`
- `KEY_PASSWORD`
- `KEY_ALIAS` (defaults to `upload`)

## Backend notes

- **Fund sources:** the server has no built-in fund sources. An admin creates them under Admin → Master data → Fund Sources, and every entry must name an active one. The entry wizard has a fund source step (before Remarks) and shows an "ask an admin" message when none exist.
- **Receipts:** `POST /api/entries` embeds the receipt as base64 in a JSON body capped at 2 MB, so images are compressed to about 1.2 MB and larger PDFs are rejected on the device.
- **Offline:** Room caches read-only snapshots. Creating, editing, voiding or restoring records is blocked offline; there is no local write queue.
- **Route drift check:** `python tools/verify_api_contract.py ../ledger/server/api.ts` compares the web server's routes with the Retrofit declarations (methods and paths only).
