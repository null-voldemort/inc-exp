import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.net.URI

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

val rawAppVersionCode = project.findProperty("APP_VERSION_CODE")?.toString()
val appVersionCode = rawAppVersionCode?.toIntOrNull()
  ?: if (rawAppVersionCode == null) 10000 else throw org.gradle.api.GradleException(
    "APP_VERSION_CODE must be a whole number between 1 and 2100000000.",
  )
val appVersionName = (project.findProperty("APP_VERSION_NAME")?.toString() ?: "1.0.0").trim()
if (appVersionCode !in 1..2_100_000_000) {
  throw org.gradle.api.GradleException("APP_VERSION_CODE must be between 1 and 2100000000.")
}
if (appVersionName.isBlank()) {
  throw org.gradle.api.GradleException("APP_VERSION_NAME must not be blank.")
}
val githubRepo = (project.findProperty("GITHUB_REPO") as String?) ?: "owner/repo"
val serverBaseUrl = ((project.findProperty("SERVER_BASE_URL") as String?)
  ?: System.getenv("SERVER_BASE_URL")
  ?: "").trim()
val escapedServerBaseUrl = serverBaseUrl.replace("\\", "\\\\").replace("\"", "\\\"")

// Never produce a releasable APK/AAB that has no fixed production endpoint.
val verifyReleaseServerUrl = tasks.register("verifyReleaseServerUrl") {
  doLast {
    val parsed = runCatching { URI(serverBaseUrl) }.getOrNull()
    val validHttpsUrl = parsed != null &&
      parsed.scheme.equals("https", ignoreCase = true) &&
      !parsed.host.isNullOrBlank() &&
      parsed.rawUserInfo == null && parsed.rawQuery == null && parsed.rawFragment == null
    val validGithubRepo = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$").matches(githubRepo) && githubRepo != "owner/repo"
    if (!validHttpsUrl || !validGithubRepo) {
      throw org.gradle.api.GradleException(
        "Release builds require a valid HTTPS SERVER_BASE_URL, for example https://finance.example.com. " +
          "Do not include credentials, a query string, or a fragment. Also configure GITHUB_REPO as owner/repository. " +
          "Configure the GitHub Actions repository variable SERVER_BASE_URL.",
      )
    }
  }
}
tasks.configureEach {
  if (name == "preReleaseBuild" || name == "assembleRelease" || name == "bundleRelease") {
    dependsOn(verifyReleaseServerUrl)
  }
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.incomeexpense.qkzmvn"
    minSdk = 26
    targetSdk = 36
    versionCode = appVersionCode
    versionName = appVersionName

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    buildConfigField("String", "GITHUB_REPO", "\"$githubRepo\"")
    buildConfigField("String", "SERVER_BASE_URL", "\"$escapedServerBaseUrl\"")
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.profileinstaller)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.coil.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.logging.interceptor)
  implementation(libs.okhttp)
  implementation(libs.okhttp.sse)
  implementation(libs.retrofit)
  implementation(libs.retrofit.converter.kotlinx.serialization)
  // Unused template dependencies kept commented to minimize APK size:
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  // implementation(libs.converter.moshi)
  // implementation(libs.moshi.kotlin)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}
