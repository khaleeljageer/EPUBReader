package com.jskaleel.epub.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

private const val TEST_RUNNER = "androidx.test.runner.AndroidJUnitRunner"

internal fun Project.configureAndroidApplication(extension: ApplicationExtension) {
    extension.apply {
        compileSdk = intVersion("compileSdk")
        compileSdkMinor = intVersion("compileSdkMinor")
        defaultConfig {
            minSdk = intVersion("minSdk")
            targetSdk = intVersion("targetSdk")
            testInstrumentationRunner = TEST_RUNNER
        }
        compileOptions {
            sourceCompatibility = JAVA_VERSION
            targetCompatibility = JAVA_VERSION
            isCoreLibraryDesugaringEnabled = true
        }
        testOptions.unitTests.isIncludeAndroidResources = true
    }
    addCommonAndroidDependencies()
}

internal fun Project.configureAndroidLibrary(extension: LibraryExtension) {
    extension.apply {
        compileSdk = intVersion("compileSdk")
        compileSdkMinor = intVersion("compileSdkMinor")
        defaultConfig {
            minSdk = intVersion("minSdk")
            testInstrumentationRunner = TEST_RUNNER
        }
        compileOptions {
            sourceCompatibility = JAVA_VERSION
            targetCompatibility = JAVA_VERSION
            isCoreLibraryDesugaringEnabled = true
        }
        testOptions {
            targetSdk = intVersion("targetSdk")
            unitTests.isIncludeAndroidResources = true
        }
        lint.targetSdk = intVersion("targetSdk")
    }
    addCommonAndroidDependencies()
}

private fun Project.addCommonAndroidDependencies() {
    // Generated sources (Hilt/KSP, R) make Gradle think a module has tests before it really does.
    tasks.withType<Test>().configureEach { failOnNoDiscoveredTests.set(false) }
    dependencies {
        add("coreLibraryDesugaring", library("desugar-jdk-libs"))
        add("testImplementation", library("junit"))
        add("testImplementation", library("kotlinx-coroutines-test"))
        add("testImplementation", library("turbine"))
        add("testImplementation", library("robolectric"))
        add("testImplementation", library("androidx-test-core"))
        add("androidTestImplementation", library("androidx-test-runner"))
        add("androidTestImplementation", library("androidx-test-ext-junit"))
    }
}
