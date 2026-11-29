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
    implementation(libs.timber)
}
