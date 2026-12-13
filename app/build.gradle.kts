plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
// 0.5.10 starts a new, dedicated Stable line. Never substitute the Debug key.
// Values come from user-local ~/.gradle/gradle.properties or environment, never Git.
val lumiStoreFile = providers.gradleProperty("LUMI_STORE_FILE")
    .orElse(providers.environmentVariable("LUMI_STORE_FILE")).orNull
val lumiStorePassword = providers.gradleProperty("LUMI_STORE_PASSWORD")
    .orElse(providers.environmentVariable("LUMI_STORE_PASSWORD")).orNull
val lumiAlias = providers.gradleProperty("LUMI_KEY_ALIAS")
    .orElse(providers.environmentVariable("LUMI_KEY_ALIAS")).orNull
val lumiKeyPassword = providers.gradleProperty("LUMI_KEY_PASSWORD")
    .orElse(providers.environmentVariable("LUMI_KEY_PASSWORD")).orNull
val lumiHasStableKey = listOf(lumiStoreFile, lumiStorePassword, lumiAlias, lumiKeyPassword)
    .all { !it.isNullOrBlank() }

// A deliberately named, non-distributable CI artifact. The signed workflow
// never sets this switch. The APK has a different filename, not a different app ID.
val lumiUnsignedCandidate = providers.gradleProperty("LUMI_UNSIGNED_CANDIDATE").orNull == "true"
if (lumiUnsignedCandidate) {
    check(System.getenv("GITHUB_ACTIONS") == "true" &&
        System.getenv("GITHUB_REPOSITORY") == "C666249/LumiFloat" &&
        System.getenv("GITHUB_REF") == "refs/heads/main" &&
        System.getenv("LUMI_BUILD_PURPOSE") == "unsigned-candidate" &&
        listOf(lumiStoreFile, lumiStorePassword, lumiAlias, lumiKeyPassword).all { it.isNullOrBlank() }) {
        "Unsigned candidate requires the dedicated, credential-free main CI pipeline."
    }
}

android {
    namespace = "com.lumi.floatstudy"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.lumi.floatstudy"
        minSdk = 26
        targetSdk = 35
        versionCode = 22
        versionName = "0.5.10"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        create("lumiStableRelease") {
            if (lumiHasStableKey) {
                storeFile = file(lumiStoreFile!!)
                storePassword = lumiStorePassword
                keyAlias = lumiAlias
                keyPassword = lumiKeyPassword
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (lumiHasStableKey) signingConfig = signingConfigs.getByName("lumiStableRelease")
        }
    }
    applicationVariants.all {
        val variant = this
        variant.outputs.all {
            val fileSuffix = when {
                variant.buildType.name == "debug" -> "Debug"
                lumiUnsignedCandidate -> "UNSIGNED-CANDIDATE"
                else -> "Release"
            }
            val productName = if (variant.applicationId.endsWith(".beta")) "LumiFloat-Beta" else "LumiFloat-Stable"
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                "${productName}-V${variant.versionName}-${fileSuffix}.apk"
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.savedstate:savedstate:1.3.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// An unsigned release is not a deliverable. Fail instead of silently producing one.
tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
    doFirst {
        if (lumiUnsignedCandidate) {
            check(name == "assembleRelease") { "Unsigned App Bundles are not supported" }
            return@doFirst
        }
        check(lumiHasStableKey) {
            "Release signing is not configured. See docs/SIGNING_AND_RELEASE.md. " +
            "Use only the fixed LumiFloat Stable key established at 0.5.10."
        }
        check(file(lumiStoreFile!!).isFile) { "LUMI_STORE_FILE does not exist" }
    }
}
