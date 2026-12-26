import groovy.json.JsonOutput
import groovy.json.JsonSlurper

// The natural Tamil voice for :reader: the model, its English-word lexicon and ONNX Runtime. No code of its own; the
// reader finds these at run time. It brings :reader with it, so a host app needs only this dependency.
plugins {
    alias(libs.plugins.epub.android.library)
    alias(libs.plugins.epub.maven.publish)
}

android {
    namespace = "com.jskaleel.epub.voice.tamil"
    resourcePrefix = "epub_"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}

/** The voices the model was trained with (keys of `voices` in its config.json). */
val knownNaturalVoices = listOf("female", "male")
val naturalVoices: List<String> = providers.gradleProperty("epubReader.naturalVoices").get()
    .split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
if (naturalVoices.isEmpty() || !knownNaturalVoices.containsAll(naturalVoices)) {
    throw GradleException("epubReader.naturalVoices: $naturalVoices; use one or more of $knownNaturalVoices")
}
val naturalVoiceModelDir: File = rootProject.file(providers.gradleProperty("epubReader.naturalVoiceModelDir").get())

/**
 * Copies the model into the AAR's assets (`epub_reader/tts/indic-tiny-tts-tamil`), keeping only the chosen voices in
 * config.json so the reader offers just those.
 */
abstract class BundleNaturalVoiceTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val modelDir: DirectoryProperty

    @get:Input
    abstract val voices: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun bundle() {
        val out = outputDir.get().asFile.apply { deleteRecursively() }
        val source = modelDir.get().asFile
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

val bundleNaturalVoice = tasks.register<BundleNaturalVoiceTask>("bundleNaturalVoice") {
    modelDir.set(naturalVoiceModelDir)
    voices.set(naturalVoices)
    outputDir.set(layout.buildDirectory.dir("generated/epubNaturalVoice"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(bundleNaturalVoice, BundleNaturalVoiceTask::outputDir)
    }
}

dependencies {
    api(project(":reader"))
    implementation(libs.onnxruntime.android)
}

mavenPublishing {
    pom {
        name.set("Epub Reader: natural Tamil voice (ONNX)")
        description.set("Epub Reader with an on-device natural Tamil voice (Indic Tiny TTS on ONNX Runtime).")
        licenses {
            license {
                name.set("Creative Commons Attribution 4.0 International (voice model)")
                url.set("https://creativecommons.org/licenses/by/4.0/legalcode")
            }
        }
    }
}
