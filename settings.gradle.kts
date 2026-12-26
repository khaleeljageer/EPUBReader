pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "SampleEpub"

// Sample host app that shows how to embed the reader.
include(":app")
// The ebook reader library (com.jskaleel.epub). Add it to any app with implementation(project(":reader")) or from Maven.
include(":reader")
// Optional: the reader plus the natural Tamil voice (model and ONNX Runtime).
include(":reader-tamil-voice-onnx")
include(":baselineprofile")
