plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val releaseKeystore = providers.environmentVariable("CIRVUE_KEYSTORE")
    .orElse(providers.gradleProperty("cirvue.keystore"))
val releaseStorePassword = providers.environmentVariable("CIRVUE_KEYSTORE_PASSWORD")
    .orElse(providers.gradleProperty("cirvue.keystorePassword"))
val releaseKeyAlias = providers.environmentVariable("CIRVUE_KEY_ALIAS")
    .orElse(providers.gradleProperty("cirvue.keyAlias"))
val releaseKeyPassword = providers.environmentVariable("CIRVUE_KEY_PASSWORD")
    .orElse(providers.gradleProperty("cirvue.keyPassword"))

android {
    namespace = "app.cirvue"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    // Also used to strip native debug symbols from the APK.
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        applicationId = "app.cirvue"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        // The vision runtime is built for 64-bit ARM only. See vlm/build.gradle.kts.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (listOf(releaseKeystore, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
                .all { it.isPresent }) {
            create("release") {
                storeFile = file(releaseKeystore.get())
                storePassword = releaseStorePassword.get()
                keyAlias = releaseKeyAlias.get()
                keyPassword = releaseKeyPassword.get()
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":ocr"))
    implementation(project(":vlm"))
    implementation(libs.kit.ui)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
