# Fixed server endpoint configuration

The Android app no longer provides a user-editable server URL. The endpoint is compiled into each APK/AAB from `SERVER_BASE_URL`.

## Configure GitHub once

1. Open the GitHub repository that builds Income & Expense.
2. Go to **Settings → Secrets and variables → Actions → Variables**.
3. Select **New repository variable**.
4. Set the name to `SERVER_BASE_URL`.
5. Set the value to your production HTTPS origin, for example `https://finance.example.com`. You may also include `/api` or `/api/`; the app normalizes the endpoint.
6. Save the variable.

The Release workflow reads `${{ vars.SERVER_BASE_URL }}` and passes it to Gradle as `-PSERVER_BASE_URL`. If it is missing or is not HTTPS, the release build stops with an error rather than publishing an incorrectly configured app.

## Build / release

Create a version tag or run the **Release Signed APK & AAB** workflow manually. The resulting APK is already configured for the server. End users install it and sign in; they do not enter the endpoint.

For a local release build, pass the same Gradle property explicitly:

```powershell
.\gradlew :app:assembleRelease -PSERVER_BASE_URL="https://finance.example.com"
```

## Important security note

`SERVER_BASE_URL` is an endpoint, not a password. It is embedded in the APK and can be extracted by inspecting the package. Do not put database passwords, signing credentials, API secrets, or other private credentials in this variable. Keep those on the backend or in GitHub Secrets as appropriate.
