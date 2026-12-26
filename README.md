# Epub Reader for Android

An EPUB reader library for Android (Readium + Jetpack Compose) with Tamil support, and a sample host app.

| Module | What it is |
|--------|------------|
| `:reader` | The library, `io.github.khaleeljageer:epub-reader`. Public API: `EpubReader`, `EpubReaderConfig`, `EpubSource`, `EpubLibrary` |
| `:reader-tamil-voice-onnx` | `io.github.khaleeljageer:epub-reader-tamil-voice-onnx`: the library plus a natural Tamil voice that runs on the device |
| `:app` | Sample host app (`com.example.sampleepub`) |
| `tts-models/` | The natural Tamil voice model that gets bundled into `:reader-tamil-voice-onnx` |

## Using the library

The host app must use Hilt (`@HiltAndroidApp` on its `Application`).

Add **one** of these from Maven Central:

```kotlin
dependencies {
    // System text-to-speech voices only
    implementation("io.github.khaleeljageer:epub-reader:1.4.0")

    // Or: the same reader plus the natural Tamil voices (female and male)
    implementation("io.github.khaleeljageer:epub-reader-tamil-voice-onnx:1.4.0")
}
```

The API is the same. The voice library brings `epub-reader` with it and adds a 50 MB model and ONNX Runtime (26–45 MB of
native code per ABI).

```kotlin
EpubReader.open(context, EpubReaderConfig(EpubSource.FromUri(uri)))
```

### Dictionary (1.3.0)

Selecting a word (or a phrase of up to three words) offers **Dictionary**, which shows its meaning from
[Sorkuvai](https://sorkuvai.tn.gov.in), Tamil → English and English → Tamil. It needs internet, so the library now
declares the `INTERNET` permission. Only the selected word is sent, and only when the user taps Dictionary; mention it
in your app's privacy policy.

### Books without a title (1.2.1)

Some EPUBs have no `dc:title`. Pass the name to show instead, such as the name of the file the user picked:
`library.import(uri, title = "…")` or `EpubReaderConfig(source, title = "…")`. The book's own title always wins.
Without one, the reader keeps the title it stored for that book before, and otherwise uses the file name without
`.epub`. Host apps that store books under generated names (a hash, say) should pass it at import.

### Listening without the reader screen (1.2.0)

`EpubReader.listen(context, config)` reads a book aloud from where the reader left off, with the voice and speed
saved for its language, without opening the reader. It returns null when reading started, or a `ListenProblem`.

To list books in **Android Auto**, bind an `EpubListeningCatalog` with Hilt and declare the app as a car media app:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
abstract class AutoModule {
    @Binds abstract fun bindCatalog(impl: MyCatalog): EpubListeningCatalog
}
```

```xml
<!-- AndroidManifest.xml, inside <application> -->
<meta-data android:name="com.google.android.gms.car.application" android:resource="@xml/automotive_app_desc" />
<!-- res/xml/automotive_app_desc.xml -->
<automotiveApp><uses name="media" /></automotiveApp>
```

The catalogue gives the browse tree (at most 4 top-level folders), search, and the book for an id. Cover URIs must be
`content://` from a provider with `android:grantUriPermissions="true"`: the reader grants the car read access. Car
buttons: previous/next sentence, back about 30 s (5 sentences) and next chapter. Pressing play with nothing loaded
resumes the last book. Without a catalogue, nothing changes: the media service only backs the notification.

The car button labels are the `epub_listen_back` and `epub_listen_next_chapter` strings; a host can translate them
by defining the same names in its own `values-xx` folders.

With `epub-reader-tamil-voice-onnx`, also keep the model uncompressed in the host app:

```kotlin
android {
    androidResources { noCompress += "onnx" }
}
```

## Developing the reader and an app together

A Gradle composite build makes an app use this checkout instead of the published library. In the app's
`settings.gradle.kts`:

```kotlin
// ~/.gradle/gradle.properties: epubReader.localPath=/path/to/EPUBReader
providers.gradleProperty("epubReader.localPath").orNull?.let { path ->
    includeBuild(path) {
        dependencySubstitution {
            substitute(module("io.github.khaleeljageer:epub-reader")).using(project(":reader"))
            substitute(module("io.github.khaleeljageer:epub-reader-tamil-voice-onnx"))
                .using(project(":reader-tamil-voice-onnx"))
        }
    }
}
```

Without the property the app uses the published version. Keep the Android Gradle Plugin and Kotlin versions of both
projects aligned. `./gradlew publishToMavenLocal` also still works, and needs no signing key.

## Releasing to Maven Central

1. Set `epubReaderVersion` in `gradle.properties` and commit.
2. Push a tag with the same version, e.g. `v1.4.0`. The `Release` workflow tests, signs and uploads both libraries.
3. Check the upload at [central.sonatype.com](https://central.sonatype.com) and press **Publish**. A published version
   can't be changed or deleted.

One-time setup: verify the `io.github.khaleeljageer` namespace on the Central Portal, publish the GPG public key to a key
server, and add these GitHub Actions secrets:

| Secret | Value |
|--------|-------|
| `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD` | A user token from the Central Portal (not the login) |
| `SIGNING_KEY` | Output of `gpg --export-secret-keys --armor <key id>` |
| `SIGNING_KEY_PASSWORD` | The key's passphrase |

### Build parameters

Defaults are in `gradle.properties`; override one for a single run with `-P<name>=<value>`.

| Parameter | What it sets | Default |
|-----------|--------------|---------|
| `epubReaderVersion` | The version of both libraries | `1.4.0` |
| `epubReader.naturalVoices` | Voices in the voice library: `female`, `male` or `female,male`. Both share one model, so one voice is no smaller | `female,male` |
| `epubReader.naturalVoiceModelDir` | The model folder to bundle (`config.json` + `onnx/`), relative to the root project | `tts-models/indic-tiny-tts-tamil` |

## Building and testing

```sh
./gradlew assembleDebug          # build
./gradlew testDebugUnitTest      # unit tests
./gradlew lint ktlintCheck       # lint
```

Design, architecture and conventions are in [`CLAUDE.md`](CLAUDE.md). The natural voice engine, benchmarks and model
setup are in [`tools/indic-tts/README.md`](tools/indic-tts/README.md).

## Licence

The code is licensed under the [Apache License 2.0](LICENSE). Bundled third-party work keeps its own licence; the texts
ship in each library under `assets/epub_reader/licenses/`:

- Fonts: SIL Open Font License.
- Tamil voice model: [Indic Tiny TTS: Tamil](https://huggingface.co/sulabhkatiyar/indic-tiny-tts-tamil) by Sulabh Katiyar,
  trained on AI4Bharat's [Rasa](https://huggingface.co/datasets/ai4bharat/Rasa) dataset (CC BY 4.0), with the
  [Vocos](https://github.com/gemelo-ai/vocos) vocoder (MIT). **Apps that use the voice library must credit them.**
