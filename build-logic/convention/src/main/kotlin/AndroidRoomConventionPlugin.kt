import androidx.room.gradle.RoomExtension
import com.jskaleel.epub.buildlogic.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidRoomConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("androidx.room")
            pluginManager.apply("com.google.devtools.ksp")
            extensions.configure<RoomExtension> {
                schemaDirectory("$projectDir/schemas")
            }
            dependencies {
                add("implementation", library("androidx-room-runtime"))
                add("implementation", library("androidx-room-ktx"))
                add("ksp", library("androidx-room-compiler"))
                add("testImplementation", library("androidx-room-testing"))
            }
        }
    }
}
