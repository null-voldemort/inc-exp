# GitHub Build, Signing & Release Guide (Windows PowerShell)

This project is designed to build, test, lint, sign, and publish releases **100% on GitHub Actions** without requiring Android Studio or a local Android SDK on your PC.

---

## 1. Gradle Wrapper Setup (One-Time if `gradle-wrapper.jar` is Missing)

If `gradle/wrapper/gradle-wrapper.jar` is not yet committed in your repository:

1. Push the repository to GitHub.
2. Open your repository on GitHub → **Actions** tab → **Generate Gradle Wrapper** → **Run workflow**.
3. Wait ~30 seconds for the workflow to generate `gradle/wrapper/gradle-wrapper.jar` (pinned to Gradle `9.3.1`) and commit it to your branch.
4. Both **Android CI** and **Release Signed APK & AAB** also automatically bootstrap `gradle-wrapper.jar` if missing, so CI builds work even before running the manual workflow.

---

## 2. Generate Your Upload Keystore (Windows PowerShell)

You need JDK 17+ or JDK 21 installed on Windows only to run `keytool` once (for example, from [Adoptium Temurin JDK 21](https://adoptium.net/)).

> **CRITICAL WARNING — BACK UP YOUR KEYSTORE!**
> Never lose `upload-keystore.jks` or its passwords, and **never commit it to Git**.
> Android refuses app updates signed with a different key. If you lose this keystore, existing users can never install in-app updates or Play Store updates over the old app. Store an encrypted backup in a password manager and offline USB/vault.

Run in **Windows PowerShell**:

```powershell
# 1. Choose a safe folder OUTSIDE your Git repository
New-Item -ItemType Directory -Force -Path "$HOME\AndroidKeys" | Out-Null

# 2. Generate a 2048-bit RSA keystore valid for 27+ years (10,000 days)
#    IMPORTANT: Keep -alias upload to match app/build.gradle.kts!
keytool -genkeypair -v `
  -keystore "$HOME\AndroidKeys\upload-keystore.jks" `
  -alias upload `
  -keyalg RSA `
  -keysize 2048 `
  -validity 10000
```

Answer the prompts (enter a strong keystore password and key password, plus your organization details).

---

## 3. Base64-Encode the Keystore (Windows PowerShell)

Convert `upload-keystore.jks` into a single-line Base64 string and copy it to your clipboard:

```powershell
$bytes = [System.IO.File]::ReadAllBytes("$HOME\AndroidKeys\upload-keystore.jks")
$b64 = [System.Convert]::ToBase64String($bytes)
$b64 | Set-Clipboard
Write-Host "Copied Base64 keystore ($($b64.Length) chars) to clipboard."
```

---

## 4. Configure the 4 GitHub Repository Secrets

On GitHub, open your repository → **Settings** → **Secrets and variables** → **Actions** → **New repository secret** and add:

| Secret Name | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | Paste the single-line Base64 string from your clipboard |
| `ANDROID_KEYSTORE_PASSWORD` | Your keystore password |
| `ANDROID_KEY_ALIAS` | `upload` *(must be `upload` to match `app/build.gradle.kts`)* |
| `ANDROID_KEY_PASSWORD` | Your key password |

> **In-App Updates Repository Setting:** Update `GITHUB_REPO=your-username/your-repo` in `gradle.properties` (for local builds; release CI automatically injects `${{ github.repository }}`). Note that unauthenticated in-app update checks require the GitHub repository (or its Releases) to be **public**.

---

## 5. Deterministic `versionCode` Rule

Release builds compute `versionCode` deterministically from semantic tags `vMAJOR.MINOR.PATCH`:

```
versionCode = MAJOR * 10000 + MINOR * 100 + PATCH
```

Examples:
- `v1.0.0` → `10000` (default in `gradle.properties`)
- `v1.0.1` → `10001`
- `v1.2.5` → `10205`
- `v2.0.0` → `20000`

*(Keep `MINOR` and `PATCH` under 100 so `versionCode` always strictly increases.)*

---

## 6. Triggering a Signed Release

### Option A — Push a Git Tag (PowerShell)

```powershell
git tag v1.0.1
git push origin v1.0.1
```

### Option B — Manual Trigger (`workflow_dispatch`)

1. Open GitHub → **Actions** → **Release Signed APK & AAB** → **Run workflow**.
2. Enter `version` (e.g., `1.0.1`), optional `release_notes`, `mandatory_update`, and `min_supported_version_code`.

---

## 7. Where to Find Outputs

1. **Workflow Artifacts:** In the completed workflow run under **Artifacts** (`pace-it-ledger-release-<version>`), containing the signed `.apk`, `.aab`, and `update.json`.
2. **GitHub Releases:** In your repository's **Releases** page under tag `v<version>`, containing:
   - `pace-it-ledger-<version>.apk` (signed & `apksigner` verified)
   - `pace-it-ledger-<version>.aab` (Play Store bundle)
   - `update.json` (served at `https://github.com/<owner>/<repo>/releases/latest/download/update.json` for the in-app updater)
