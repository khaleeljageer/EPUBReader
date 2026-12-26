import com.vanniktech.maven.publish.MavenPublishBaseExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Publishes a library module to Maven Central as `io.github.khaleeljageer:epub-<module name>:<epubReaderVersion>`.
 * The module sets the name and description in `mavenPublishing { pom { … } }`.
 */
class MavenPublishConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.vanniktech.maven.publish")
            val libraryVersion = providers.gradleProperty("epubReaderVersion").get()
            extensions.configure<MavenPublishBaseExtension> {
                coordinates("io.github.khaleeljageer", "epub-$name", libraryVersion)
                // Uploads only; the release goes live when it is confirmed at central.sonatype.com.
                publishToMavenCentral()
                // Central needs signatures; publishing to mavenLocal works without a key.
                if (providers.gradleProperty("signingInMemoryKey").isPresent ||
                    providers.gradleProperty("signing.keyId").isPresent
                ) {
                    signAllPublications()
                }
                pom {
                    url.set(REPO)
                    inceptionYear.set("2026")
                    licenses {
                        license {
                            name.set("The Apache License, Version 2.0")
                            url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                            distribution.set("repo")
                        }
                    }
                    developers {
                        developer {
                            id.set("khaleeljageer")
                            name.set("Khaleel Jageer")
                            url.set("https://github.com/khaleeljageer")
                        }
                    }
                    scm {
                        url.set(REPO)
                        connection.set("scm:git:$REPO.git")
                        developerConnection.set("scm:git:ssh://git@github.com/khaleeljageer/EPUBReader.git")
                    }
                }
            }
        }
    }

    private companion object {
        const val REPO = "https://github.com/khaleeljageer/EPUBReader"
    }
}
