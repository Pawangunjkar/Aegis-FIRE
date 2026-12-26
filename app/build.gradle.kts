import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

val envProperties = Properties().apply {
  val envFile = rootProject.file(".env")
  val fallbackFile = rootProject.file(".env.example")
  when {
    envFile.exists() -> envFile.inputStream().use { load(it) }
    fallbackFile.exists() -> fallbackFile.inputStream().use { load(it) }
  }
}

fun releaseAdmobProp(key: String, fallback: String): String {
  val raw = System.getenv(key) ?: envProperties.getProperty(key) ?: fallback
  return raw.trim().trim('"').ifEmpty { fallback }
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.pawangunjkar.aegisfire"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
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
      signingConfig = signingConfigs.getByName("release")

      val appId = releaseAdmobProp("ADMOB_APP_ID", "ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY")
      val bannerId = releaseAdmobProp("ADMOB_BANNER_ID", "ca-app-pub-XXXXXXXXXXXXXXXX/1111111111")
      val interstitialId = releaseAdmobProp("ADMOB_INTERSTITIAL_ID", "ca-app-pub-XXXXXXXXXXXXXXXX/2222222222")
      val rewardedId = releaseAdmobProp("ADMOB_REWARDED_ID", "ca-app-pub-XXXXXXXXXXXXXXXX/3333333333")

      buildConfigField("String", "ADMOB_APP_ID", "\"$appId\"")
      buildConfigField("String", "ADMOB_BANNER_ID", "\"$bannerId\"")
      buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$interstitialId\"")
      buildConfigField("String", "ADMOB_REWARDED_ID", "\"$rewardedId\"")
      manifestPlaceholders["admobAppId"] = appId
    }
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")

      // Debug builds ALWAYS use Google's official test AdMob IDs
      val testAppId = "ca-app-pub-3940256099942544~3347511713"
      buildConfigField("String", "ADMOB_APP_ID", "\"$testAppId\"")
      buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-3940256099942544/6300978111\"")
      buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
      buildConfigField("String", "ADMOB_REWARDED_ID", "\"ca-app-pub-3940256099942544/5224354917\"")
      manifestPlaceholders["admobAppId"] = testAppId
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

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.addAll(
    listOf(
      "FIREBASE_APPCHECK_DEBUG_TOKEN",
      "ADMOB_APP_ID",
      "ADMOB_BANNER_ID",
      "ADMOB_INTERSTITIAL_ID",
      "ADMOB_REWARDED_ID"
    )
  )
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

val validateReleaseAdMobIds by tasks.registering {
  group = "verification"
  description = "Validates that release AdMob IDs from environment or .env are valid production IDs."

  val keys = listOf(
    "ADMOB_APP_ID",
    "ADMOB_BANNER_ID",
    "ADMOB_INTERSTITIAL_ID",
    "ADMOB_REWARDED_ID"
  )
  val resolvedValues = keys.associateWith { key ->
    (System.getenv(key) ?: envProperties.getProperty(key))
      ?.trim()
      ?.trim('"')
      .orEmpty()
  }

  doLast {
    val appIdPattern = """^ca-app-pub-\d{16}~\d{10}$"""
    val unitIdPattern = """^ca-app-pub-\d{16}/\d{10}$"""
    val appIdRegex = Regex(appIdPattern)
    val unitIdRegex = Regex(unitIdPattern)
    val testPublisherId = "3940256099942544"

    val errors = mutableListOf<String>()
    resolvedValues.forEach { (key, rawValue) ->
      val pattern = if (key == "ADMOB_APP_ID") appIdRegex else unitIdRegex
      when {
        rawValue.isEmpty() ->
          errors.add("$key is missing or empty.")
        rawValue.contains(testPublisherId) ->
          errors.add("$key uses Google's test publisher ID ($testPublisherId), which is forbidden in release builds.")
        !pattern.matches(rawValue) ->
          errors.add("$key has invalid format '$rawValue' (expected ${pattern.pattern}).")
      }
    }

    if (errors.isNotEmpty()) {
      throw GradleException(
        "Invalid or missing AdMob configuration for release build:\n - " +
          errors.joinToString("\n - ")
      )
    }
  }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
  dependsOn(validateReleaseAdMobIds)
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)
  implementation(libs.billing.ktx)
  implementation(libs.play.review)
  implementation(libs.play.review.ktx)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
