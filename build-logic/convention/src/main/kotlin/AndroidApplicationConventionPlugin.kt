import com.android.build.api.dsl.ApplicationExtension
import extensions.config.libs
import extensions.gradle.ApplicationExtensionTool
import extensions.gradle.MODULE_SETUP_EXTENSION_NAME
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

class AndroidApplicationConventionPlugin: AndroidBaseConventionPlugin() {
    override val Project.commonExtension: ApplicationExtension
        get() = extensions.getByType(ApplicationExtension::class)

    override fun apply(target: Project) {
        target.run {
            with(pluginManager) {
                apply("com.android.application")
                apply("carbros.android.koin")
                apply("carbros.android.secrets")
            }

            extensions.add(
                MODULE_SETUP_EXTENSION_NAME,
                ApplicationExtensionTool(target),
            )

            dependencies {
                "implementation"(libs.timber)
                "implementation"(libs.kotlinx.datetime)
                "implementation"(libs.bundles.connectivityAndroid)
                "implementation"(libs.androidx.core.ktx)
                "implementation"(libs.androidx.core.splashscreen)
                "implementation"(libs.androidx.lifecycle.process)
            }

            super.apply(this)
        }
    }
}
