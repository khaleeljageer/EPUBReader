# Epub Reader for Android

An EPUB reader library for Android (Readium + Jetpack Compose) with Tamil support, and a sample host app.

| Module | What it is |
|--------|------------|
| `:reader` | The library, `com.jskaleel.epub:reader`. Public API: `EpubReader`, `EpubReaderConfig`, `EpubSource`, `EpubLibrary` |
| `:app` | Sample host app (`com.example.sampleepub`) |
| `tts-models/` | The natural Tamil voice model that gets bundled into the library (see below) |

## Using the library

The host app must use Hilt (`@HiltAndroidApp` on its `Application`).

```kotlin
dependencies {
    implementation("com.jskaleel.epub:reader:1.1.0-alpha") // from mavenLocal()
}
```

```kotlin
EpubReader.open(context, EpubReaderConfig(EpubSource.FromUri(uri)))
```

If the library is published with natural voices, also keep the model uncompressed in the host app:

```kotlin
android {
    androidResources { noCompress += "onnx" }
}
```

## Publishing to mavenLocal

```sh
./gradlew :reader:publishToMavenLocal
```

The version is `epubReaderVersion` in `gradle.properties`.

### Choosing the natural voices to ship

Decide this **before publishing**: the voices are bundled into the AAR. Set them in `gradle.properties` or pass them
with `-P`.

| Property | Values | Default |
|----------|--------|---------|
| `epubReader.naturalVoices` | `female`, `male`, `female,male`, or `none` | `female,male` |
| `epubReader.naturalVoiceModelDir` | Model folder (`config.json` + `onnx/`), relative to the root project | `tts-models/indic-tiny-tts-tamil` |

```sh
./gradlew :reader:publishToMavenLocal                                   # both voices
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=female # Natural · Female only
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=male   # Natural · Male only
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=none   # system voices only
```

What each choice ships:

| Choice | Model in AAR | ONNX Runtime dependency | Voices on the Listen screen |
|--------|-------------:|-------------------------|-----------------------------|
| `female,male` | 50 MB | yes (26–45 MB native code per ABI) | System voices + Natural · Female, Natural · Male |
| `female` or `male` | 50 MB | yes | System voices + that one natural voice |
| `none` | — | no (not in the POM) | System voices only |

- Both voices live in the **same** three ONNX graphs, so shipping one voice is no smaller than shipping two. Only
  `none` reduces the size.
- The bundled `config.json` lists only the chosen voices. A user who had picked a voice that isn't shipped falls back
  to the first available voice.
- To change the size/quality trade-off, point `epubReader.naturalVoiceModelDir` at another model variant (fp32,
  int8 vocoder, int8 all graphs). See [`tools/indic-tts/README.md`](tools/indic-tts/README.md).
- An unknown voice name fails the build. Publishing fails if voices are chosen but the model folder is missing; other
  builds only print a warning and bundle nothing.

To check what was bundled without publishing:

```sh
./gradlew :reader:assembleRelease -PepubReader.naturalVoices=female
unzip -l reader/build/outputs/aar/reader-release.aar | grep epub_reader/tts
```

## Building and testing

```sh
./gradlew assembleDebug          # build
./gradlew testDebugUnitTest      # unit tests
./gradlew lint ktlintCheck       # lint
```

Design, architecture and conventions are in [`CLAUDE.md`](CLAUDE.md). The natural voice engine, benchmarks and model
setup are in [`tools/indic-tts/README.md`](tools/indic-tts/README.md).
