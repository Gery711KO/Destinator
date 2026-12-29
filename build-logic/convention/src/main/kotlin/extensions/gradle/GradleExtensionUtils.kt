package extensions.gradle

import androidx.room.gradle.RoomExtension
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import extensions.config.libs
import extensions.config.projectConfigs
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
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
        "implementation"(libs.coil.compose)
        "implementation"(libs.coil.network)
    }
}

fun Project.setupNavigation3() {
    dependencies {
        "implementation"(libs.bundles.navigation3)
    }
}

fun Project.setupRoom() {
    pluginManager.apply("androidx.room")
    pluginManager.apply("com.google.devtools.ksp")

    extensions.configure<RoomExtension> {
        // The directory where schemas should be stored.
        schemaDirectory("$projectDir/schemas")
    }

    dependencies {
        "implementation"(libs.androidx.room.runtime)
        "implementation"(libs.androidx.room.ktx)
        "ksp"(libs.androidx.room.compiler)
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
