BUILD FIX — obsolete server setup screen

Replace this file at:
app/src/main/java/com/example/ui/auth/ServerUrlSetupScreen.kt

The previous screen referenced string resources that were intentionally removed when server
configuration moved to the GitHub Actions build configuration. The app no longer routes to this
screen. This replacement removes the UI code, so the old string resources do not need to be
restored and users cannot configure a server inside the app.

After replacing this file, rerun:
./gradlew :app:testDebugUnitTest --no-daemon --stacktrace

The Android CI log's https://ci.invalid value is the debug-only fallback in android.yml. For a
signed release, set the repository Actions variable SERVER_BASE_URL to the real HTTPS production
origin; the release workflow validates it before building.
