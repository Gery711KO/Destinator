package extensions.gradle

import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Base extension convention plugins.
 * Uses Gradle Property API for lazy evaluation and configuration caching.
 */
class LibraryExtensionTool(private val project: Project) {

    private val subProjects = project.rootProject.subprojects.mapNotNull { subProject ->
        if (filteredModules.contains(subProject.path).not()) subProject.path
        else null
    }

    fun setup(
        layer: ProjectModule,
        autoConfigureModules: Boolean = true,
        configExtra: Project.() -> Unit = {},
    ) {
        with(project) {
            val moduleString = moduleStringFromLayerAndSuffix()

            setNamespace()
            setupSerialization()

            if (autoConfigureModules) includeProjects(
                getAllowedProjects(layer.allowedProjectDependencies).filter { it != moduleString }
            )

            configExtra()
        }
    }

    private fun Project.moduleStringFromLayerAndSuffix(): String = project.path

    private fun Project.includeProjects(projects: List<String>) {
        logger.lifecycle("Auto configure: $projects")
        with(project) {
            dependencies {
                projects.forEach {
                    "implementation"(project(it))
                }
            }
        }
    }

    private fun getAllowedProjects(
        allowedModules: List<ProjectModule>,
    ): List<String> = allowedModules.flatMap { module ->
        subProjects.filter {
            it.contains(module.path)
        }
    }.distinct()
}
