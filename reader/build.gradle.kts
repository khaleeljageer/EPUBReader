plugins {
    alias(libs.plugins.epub.android.library)
    alias(libs.plugins.epub.android.compose)
    alias(libs.plugins.epub.android.room)
    alias(libs.plugins.epub.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.baselineprofile)
    `maven-publish`
}

// Maven coordinates: com.jskaleel.epub:reader:<version>. Publish with `./gradlew :reader:publishToMavenLocal`.
group = "com.jskaleel.epub"
version = providers.gradleProperty("epubReaderVersion").get()

android {
    namespace = "com.jskaleel.epub"
    // Library resources must not clash with the host app's.
    resourcePrefix = "epub_"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

kotlin {
    // Only the documented entry points (com.jskaleel.epub.EpubReader & co.) are public.
    explicitApi()
    compilerOptions {
        // Readium marks parts of the preferences and decorations API as experimental.
        optIn.add("org.readium.r2.shared.ExperimentalReadiumApi")
    }
}

// Ships a baseline profile for the reader's own code, so host apps get it precompiled on install (page turns and
// opening a book don't wait for the JIT). Regenerate with `./gradlew :reader:generateBaselineProfile` on a device.
baselineProfile {
    filter { include("com.jskaleel.epub.**") }
}

dependencies {
    baselineProfile(project(":baselineprofile"))
    // Ebook engine. Readium types stay inside com.jskaleel.epub.engine.
    implementation(libs.bundles.readium)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.layout)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)
    implementation(libs.timber)

    // Natural Tamil voice (feasibility): indic-tiny-tts ONNX graphs, see engine/tts/indic.
    implementation(libs.onnxruntime.android)
    testImplementation(libs.onnxruntime.jvm)
}

// JVM unit tests run the model with the desktop ONNX Runtime; the Android AAR's classes would shadow it.
configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
    exclude(group = "com.microsoft.onnxruntime", module = "onnxruntime-android")
}

// Opt-in parity test against the Python runtime (IndicTtsModelParityTest): -Pindic.model.dir=… -Pindic.parity.dir=…
tasks.withType<Test>().configureEach {
    listOf("indic.model.dir", "indic.parity.dir").forEach { key ->
        providers.gradleProperty(key).orNull?.let { systemProperty(key, it) }
    }
}

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "reader"
            afterEvaluate { from(components["release"]) }
            pom {
                name.set("Epub Reader")
                description.set("Android EPUB reader library (Readium + Jetpack Compose) with Tamil support.")
            }
        }
    }
}
