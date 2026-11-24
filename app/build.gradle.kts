plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.ambientintent.olymp"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ambientintent.olymp"
        minSdk = 35
        targetSdk = 35
        versionCode = 5
        versionName = "1.1.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters.add("arm64-v8a") }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // Debug key until store signing is set up; lets the shrunk build be installed and tested.
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
                "pico-sdk-rules.pro"
            )
            // These two AARs' rules keep the whole Kotlin stdlib; pico-sdk-rules.pro has the rest.
            optimization {
                keepRules {
                    ignoreFrom("com.pico.spatial.core:core", "com.pico.spatial.foundation:foundation")
                }
            }
            buildConfigField("boolean", "LAUNCH_SCRIPTS", "false")
        }
        debug {
            buildConfigField("boolean", "LAUNCH_SCRIPTS", "true")
        }
        // Release code (R8-shrunk) that can still be driven by debug launch scripts in the emulator.
        create("staging") {
            initWith(getByName("release"))
            isDebuggable = true
            matchingFallbacks += "release"
            buildConfigField("boolean", "LAUNCH_SCRIPTS", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    // PICO loads splats through AssetFileDescriptor / mmap, which needs them stored uncompressed.
    androidResources {
        noCompress += listOf("spz", "ply")
        // Only the app's two languages: drops the libraries' strings for ~90 other locales (0.2 MB).
        localeFilters += listOf("en", "zh-rCN")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // classes.dex compressed in the APK (4.2 -> 1.8 MB of download): the store ships one APK, so the
    // download is what counts; the system unpacks it once at install.
    packaging {
        dex {
            useLegacyPackaging = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(platform(libs.spatial.bom))
    implementation(libs.spatial.core)
    implementation(libs.spatial.ui.platform)
    implementation(libs.spatial.ui.foundation)
    implementation(libs.spatial.ui.design)
    implementation(libs.spatial.ui.sense)
    implementation(libs.spatial.ui.tracking)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    // Compose tooling (layout inspector, previews) is for debug builds only.
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.tooling.preview)
}

configurations.all {
    resolutionStrategy {
        exclude("androidx.compose.ui", "ui")
        exclude("androidx.compose.ui", "ui-graphics")
        exclude("androidx.compose.ui", "ui-text")
        exclude("androidx.compose.foundation", "foundation")
    }
}
