plugins {
    alias(libs.plugins.epub.android.application)
    alias(libs.plugins.epub.android.compose)
    alias(libs.plugins.epub.hilt)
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
                enable = false
            }
            // Sample app only: lets a release build be installed for performance checks.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    // The ebook reader library. Any Hilt app can depend on it the same way.
    implementation(project(":reader"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.coil.compose)
    implementation(libs.timber)
}
