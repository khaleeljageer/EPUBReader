plugins {
    alias(libs.plugins.epub.android.application)
    alias(libs.plugins.epub.android.compose)
    alias(libs.plugins.epub.hilt)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.example.sampleepub"

    defaultConfig {
        applicationId = "com.example.sampleepub"
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
            // Sample app only: lets a release build be installed for performance checks.
            signingConfig = signingConfigs.getByName("debug")
            // Phones only: ONNX Runtime adds 26–45 MB of native code per ABI, and x86 is only for emulators.
            ndk {
                abiFilters += listOf("armeabi-v7a", "arm64-v8a")
            }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // The natural Tamil voice the :reader-tamil-voice-onnx AAR bundles (assets/epub_reader/tts, 50 MB, see epubReader.naturalVoices):
    // stored uncompressed so the reader can copy it out quickly and check its size without inflating it.
    androidResources {
        noCompress += "onnx"
    }
}

dependencies {
    // The ebook reader library with the natural Tamil voice. Any Hilt app can depend on it the same way, or on
    // project(":reader") alone for the system voices only.
    implementation(project(":reader-tamil-voice-onnx"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.coil.compose)
    implementation(libs.timber)
    // Installs the reader's baseline profile when the app is sideloaded (Play does this itself).
    implementation(libs.androidx.profileinstaller)
}

// `nonMinifiedRelease` is created by the baseline profile plugin to record profiles. It must not be shrunk or
// obfuscated, or the reader's classes can't be matched by name; with AGP 9's `optimization` block the plugin's own
// switch doesn't take effect, so turn it off on the variant.
androidComponents {
    beforeVariants(selector().withBuildType("nonMinifiedRelease")) { variant ->
        variant.isMinifyEnabled = false
        variant.shrinkResources = false
    }
}
