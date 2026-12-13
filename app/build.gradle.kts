import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

// Real AdMob IDs are NOT committed. Put them in local.properties (git-ignored)
// or in ~/.gradle/gradle.properties:
//   ADMOB_APP_ID=ca-app-pub-xxxxxxxxxxxxxxxx~yyyyyyyyyy
//   ADMOB_REWARDED_AD_UNIT_ID=ca-app-pub-xxxxxxxxxxxxxxxx/zzzzzzzzzz
//   ADMOB_WIN_BONUS_AD_UNIT_ID=ca-app-pub-xxxxxxxxxxxxxxxx/wwwwwwwwww (optional)
// Debug builds ALWAYS use Google's test ads (tapping your own live ads can get
// the AdMob account suspended). Release builds use the real IDs.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun adProperty(name: String): String? =
    (localProperties.getProperty(name) ?: providers.gradleProperty(name).orNull)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

val testAdMobAppId = "ca-app-pub-3940256099942544~3347511713"
val testRewardedAdUnitId = "ca-app-pub-3940256099942544/5224354917"

val releaseAdMobAppId = adProperty("ADMOB_APP_ID")
val releaseRewardedAdUnitId = adProperty("ADMOB_REWARDED_AD_UNIT_ID")
val releaseWinBonusAdUnitId = adProperty("ADMOB_WIN_BONUS_AD_UNIT_ID")

val isReleaseBuild = gradle.startParameter.taskNames.any {
    it.contains("release", ignoreCase = true)
}

val appIdOk = releaseAdMobAppId
    ?.let { it.matches(Regex("""ca-app-pub-\d{16}~\d{10}""")) && "3940256099942544" !in it } == true
val unitIdOk = releaseRewardedAdUnitId
    ?.let { it.matches(Regex("""ca-app-pub-\d{16}/\d{10}""")) && "3940256099942544" !in it } == true

if (isReleaseBuild && (!appIdOk || !unitIdOk)) {
    throw GradleException(
        "Release build needs real AdMob IDs in local.properties:\n" +
                "  ADMOB_APP_ID=ca-app-pub-xxxxxxxxxxxxxxxx~yyyyyyyyyy\n" +
                "  ADMOB_REWARDED_AD_UNIT_ID=ca-app-pub-xxxxxxxxxxxxxxxx/zzzzzzzzzz"
    )
}

if (isReleaseBuild && releaseWinBonusAdUnitId != null &&
    (!releaseWinBonusAdUnitId.matches(Regex("""ca-app-pub-\d{16}/\d{10}""")) ||
        "3940256099942544" in releaseWinBonusAdUnitId)
) {
    throw GradleException("ADMOB_WIN_BONUS_AD_UNIT_ID must be a real rewarded ad unit ID.")
}

android {
    namespace = "com.genoma.mines"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.genoma.mines"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = testAdMobAppId
            buildConfigField("String", "ADMOB_APP_ID", "\"$testAdMobAppId\"")
            buildConfigField("String", "ADMOB_REWARDED_AD_UNIT_ID", "\"$testRewardedAdUnitId\"")
            buildConfigField("String", "ADMOB_WIN_BONUS_AD_UNIT_ID", "\"\"")
        }
        release {
            manifestPlaceholders["admobAppId"] = releaseAdMobAppId ?: testAdMobAppId
            buildConfigField("String", "ADMOB_APP_ID", "\"${releaseAdMobAppId ?: testAdMobAppId}\"")
            buildConfigField(
                "String",
                "ADMOB_REWARDED_AD_UNIT_ID",
                "\"${releaseRewardedAdUnitId ?: testRewardedAdUnitId}\""
            )
            buildConfigField(
                "String",
                "ADMOB_WIN_BONUS_AD_UNIT_ID",
                "\"${releaseWinBonusAdUnitId.orEmpty()}\""
            )
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
}

dependencies {
    // Core
    implementation(project(":core:theme"))
    implementation(project(":core:ui"))
    implementation(project(":core:session"))
    implementation(project(":core:remoteconfig"))
    implementation(project(":core:economy"))

    // Features
    implementation(project(":feature:auth"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:store"))
    implementation(project(":feature:wallet"))
    implementation(project(":feature:life"))
    implementation(project(":feature:tournament"))
    implementation(project(":feature:moregames"))
    implementation(project(":feature:userfeedback"))
    implementation(project(":feature:game"))
    implementation(project(":feature:achievements"))
    implementation(project(":feature:celebration"))
    implementation(project(":feature:profile"))
    implementation(project(":feature:home"))
    implementation(project(":feature:specialboard"))

    // Android / Compose
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.analytics)
    // Calls the verifyGemPurchase Cloud Function.
    implementation(libs.firebase.functions)
    // App Check: Play Integrity in release, debug provider in debug builds.
    releaseImplementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)

    // Google Mobile Ads Next-Gen + consent (UMP)
    implementation(libs.gma.nextgen)
    implementation(libs.google.ump)

    // Google Play Billing: real-money Gem packs
    implementation(libs.play.billing)

    // Tests
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}