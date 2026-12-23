import com.android.build.api.dsl.LibraryExtension
import extensions.config.libs
import extensions.gradle.LibraryExtensionTool
import extensions.gradle.MODULE_SETUP_EXTENSION_NAME
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

class AndroidLibraryConventionPlugin : AndroidBaseConventionPlugin() {

    override val Project.commonExtension: LibraryExtension
        get() = extensions.getByType(LibraryExtension::class)

    override fun apply(target: Project) {
        target.run {
            pluginManager.apply {
                apply("com.android.library")
                apply("carbros.android.koin")
                apply("carbros.android.secrets")
            }

            extensions.add(
                MODULE_SETUP_EXTENSION_NAME,
                LibraryExtensionTool(target)
            )

            dependencies {
                "implementation"(libs.timber)
            }

            super.apply(this)
        }
    }
}
