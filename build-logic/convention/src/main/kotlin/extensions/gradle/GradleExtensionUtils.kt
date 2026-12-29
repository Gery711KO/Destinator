package extensions.gradle

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import extensions.config.libs
import extensions.config.projectConfigs
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.findByType
import org.gradle.kotlin.dsl.getByType

internal const val MODULE_SETUP_EXTENSION_NAME = "moduleSetup"

val filteredModules = projectModules
    .filter { it.isPackageModule }
    .map { it.path }
    .plus(":app")

/**
 * Enables Compose without adding any Compose library, so a published module declares only what it uses.
 */
fun Project.setupComposeCompiler() {

    pluginManager.apply(libs.plugins.kotlin.compose.get().pluginId)
    extensions.findByType(ApplicationExtension::class)?.apply {
        buildFeatures { compose = true }
    }
    extensions.findByType(LibraryExtension::class)?.apply {
        buildFeatures { compose = true }
    }
    dependencies {
        "implementation"(platform(libs.androidx.compose.bom))
    }
}

fun Project.setupCompose() {
    setupComposeCompiler()

    dependencies {
        "implementation"(libs.bundles.compose)
    }
}

fun Project.setupNavigation3() {
    dependencies {
        "api"(libs.bundles.navigation3)
    }
}

fun Project.setupSerialization() {
    pluginManager.apply(libs.plugins.kotlin.serialization.get().pluginId)
    dependencies {
        "implementation"(libs.kotlinx.serialization.json)
    }
}

fun Project.setNamespace() {
    extensions.getByType(LibraryExtension::class).apply {
        namespace = projectConfigs.namespace
            .plus(project.path.replace(":", "."))
    }
}
