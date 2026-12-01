import groovy.json.JsonOutput
import groovy.json.JsonSlurper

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

// ---- Natural Tamil voice bundled into the AAR (decided at build/publish time, see gradle.properties) ----

/** The voices the model was trained with (keys of `voices` in its config.json). */
val knownNaturalVoices = listOf("female", "male")
val naturalVoices: List<String> = providers.gradleProperty("epubReader.naturalVoices").orElse("none").get()
    .split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() && it != "none" }.distinct()
naturalVoices.filterNot { it in knownNaturalVoices }.takeIf { it.isNotEmpty() }?.let {
    throw GradleException("epubReader.naturalVoices: unknown voice(s) $it; use any of $knownNaturalVoices, or none")
}
val naturalVoiceModelDir: File = rootProject.file(
    providers.gradleProperty("epubReader.naturalVoiceModelDir").orElse("tts-models/indic-tiny-tts-tamil").get(),
)
val bundleNaturalVoice = naturalVoices.isNotEmpty()
if (bundleNaturalVoice && !naturalVoiceModelDir.isDirectory) {
    logger.warn("epub reader: no model at $naturalVoiceModelDir, the natural voices are not bundled (publishing fails)")
}

/**
 * Copies the model into the AAR's assets (`epub_reader/tts/indic-tiny-tts-tamil`), keeping only the chosen voices in
 * config.json so the reader offers just those.
 */
abstract class BundleNaturalVoiceTask : DefaultTask() {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val modelDir: DirectoryProperty

    @get:Input
    abstract val voices: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun bundle() {
        val out = outputDir.get().asFile.apply { deleteRecursively() }
        val source = modelDir.orNull?.asFile?.takeIf { it.isDirectory } ?: return
        val target = File(out, "epub_reader/tts/indic-tiny-tts-tamil").apply { mkdirs() }
        val graphs = listOf("text_encoder", "flow_decoder", "vocoder").map { File(source, "onnx/$it.onnx") }
        graphs.filterNot { it.isFile }.takeIf { it.isNotEmpty() }?.let { throw GradleException("missing $it") }
        graphs.forEach { it.copyTo(File(target, "onnx/${it.name}")) }

        @Suppress("UNCHECKED_CAST")
        val config = JsonSlurper().parse(File(source, "config.json")) as MutableMap<String, Any?>
        val modelVoices = config["voices"] as Map<String, Any?>
        val wanted = voices.get()
        wanted.filterNot { it in modelVoices }.takeIf { it.isNotEmpty() }?.let {
            throw GradleException("the model at $source has no voice(s) $it (it has ${modelVoices.keys})")
        }
        config["voices"] = modelVoices.filterKeys { it in wanted }
        if (config["default_voice"] !in wanted) config["default_voice"] = wanted.first()
        File(target, "config.json").writeText(JsonOutput.prettyPrint(JsonOutput.toJson(config)))
    }
}

val bundleNaturalVoiceTask = tasks.register<BundleNaturalVoiceTask>("bundleNaturalVoice") {
    if (naturalVoiceModelDir.isDirectory) modelDir.set(naturalVoiceModelDir)
    voices.set(naturalVoices)
    outputDir.set(layout.buildDirectory.dir("generated/epubNaturalVoice"))
}

androidComponents {
    onVariants { variant ->
        if (bundleNaturalVoice) {
            variant.sources.assets?.addGeneratedSourceDirectory(
                bundleNaturalVoiceTask,
                BundleNaturalVoiceTask::outputDir,
            )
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
    // Without bundled voices the runtime is left out of the AAR's dependencies (the engine then reports no natural voice).
    if (bundleNaturalVoice) implementation(libs.onnxruntime.android) else compileOnly(libs.onnxruntime.android)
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

// A published AAR must contain the voices it was configured with. The message is built here, as a local, because a
// task action that reads script-level values captures the script, which the configuration cache can't store.
if (bundleNaturalVoice && !naturalVoiceModelDir.isDirectory) {
    val error = "epubReader.naturalVoices is set but there is no model at ${naturalVoiceModelDir.path}"
    tasks.matching { it.name.startsWith("publish") }.configureEach {
        doFirst { throw GradleException(error) }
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
