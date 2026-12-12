Gradle configuration-cache workaround for the signed release workflow

Replace .github/workflows/release.yml with the file in this patch.

The release build already compiled Kotlin, passed :app:testDebugUnitTest,
assembled the signed APK, and bundled the AAB. It failed only when Gradle
tried to store the configuration cache because verifyReleaseServerUrl uses a
script-backed task action. The release invocation now includes
--no-configuration-cache, preserving the URL validation and all build/tests
while skipping only configuration-cache storage for this release invocation.

No server URL, signing key, or credential is included in this patch.
