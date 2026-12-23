import extensions.config.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.koin.compiler.plugin.KoinGradleExtension

class AndroidKoinConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply(libs.plugins.koin.compiler.get().pluginId)

            extensions.configure<KoinGradleExtension> {
                compileSafety.set(true)
                strictSafety.set(true)
                userLogs.set(true)
            }

            dependencies {
                "implementation"(libs.bundles.koin)
            }
        }
    }
}
