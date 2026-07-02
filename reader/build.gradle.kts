import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/*
 * :reader — a self-contained, production-grade minimal EPUB reader library.
 *
 * Consumers must be Hilt applications (annotate their Application with @HiltAndroidApp).
 * The module contributes its own Hilt modules into SingletonComponent; see di/.
 *
 * All versions come from the root gradle/libs.versions.toml. Phase 0 introduces NO new
 * catalog entries — every dependency below already exists in the catalog.
 */
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hiltAndroid)
    kotlin("plugin.parcelize")
}

android {
    namespace = "com.jskaleel.reader"
    // Held at 36 deliberately. Direct AndroidX deps are pinned in the catalog
    // (core-ktx 1.17.0, lifecycle 2.9.4) to avoid API-37-targeted releases.
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Room schema export — checked in so migrations are reviewable in PRs.
        ksp { arg("room.schemaLocation", "$projectDir/schemas") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        // Readium requires core library desugaring (java.time, etc.).
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions { jvmTarget = JvmTarget.fromTarget("17") }
    }

    buildFeatures { compose = true }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

/*
 * Safety net for the compileSdk = 36 constraint.
 *
 * The Compose BOM can transitively pull AndroidX artifacts whose latest releases target
 * API 37. The catalog pins the *direct* offenders; this forces the same for any that arrive
 * transitively. Add lines here (not upgrade compileSdk) if a new "requires API 37" error
 * appears after a BOM bump.
 */
configurations.all {
    resolutionStrategy {
        force(
            "androidx.core:core-ktx:1.17.0",
            "androidx.lifecycle:lifecycle-runtime-ktx:2.9.4",
            "androidx.lifecycle:lifecycle-runtime-compose:2.9.4",
        )
    }
}

dependencies {
    // --- Core library desugaring (required by Readium) ---
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // --- AndroidX + Compose ---
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)          // EpubNavigatorFragment needs an AppCompat host
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // No catalog alias exists for this yet — declared directly and held at 2.9.4 by the
    // resolutionStrategy.force above (same reasoning as core-ktx: the Compose BOM's latest
    // lifecycle releases target API 37, which conflicts with compileSdk = 36).
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    // Not guaranteed transitively from material3 alone; needed for AnimatedVisibility /
    // slideInVertically in the immersive chrome. Version resolved via the BOM above.
    implementation("androidx.compose.animation:animation")
    implementation(libs.kotlinx.coroutines.android)

    // --- Hilt ---
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // --- Room (production persistence default) ---
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // --- Serialization (persisting EpubPreferences JSON) ---
    implementation(libs.kotlinx.serialization.json)

    // --- Readium: only the minimal reflowable-EPUB pieces ---
    implementation(libs.readium.shared)
    implementation(libs.readium.streamer)
    implementation(libs.readium.navigator)
    // Enabled in Phase 7 (TTS / வாசி):
    // implementation(libs.readium.navigator.media.tts)
    //
    // Deliberately NOT included (the old :epub module pulled these in):
    //   readium-lcp, media3 bundle, paging, datastore, joda-time, timber, browser, coil, retrofit

    // --- Unit tests ---
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.robolectric)

    // --- Instrumented tests ---
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.test.manifest)
}
