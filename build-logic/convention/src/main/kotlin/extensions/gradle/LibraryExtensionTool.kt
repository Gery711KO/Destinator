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

            registerCleanArchitectureCheckTask(
                currentLayer = moduleString,
                allowed = layer.allowedProjectDependencies
            )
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

    private fun Project.checkCleanDependencies(
        currentLayer: String,
        allowed: List<ProjectModule>
    ) {
        val allowedDeps = allowed.map {
            it.path + if (it.isPackageModule) ":*" else ""
        }

        val allowedDependenciesJoined = allowedDeps.joinToString { it }

        val dependencies = configurations
            .asSequence()
            .flatMap { config ->
                config.dependencies.map { it.toString() }
            }
            .distinct()
            .filter { it.contains("project") && it.contains(currentLayer).not() }
            .map {
                it.removePrefix("project '").removeSuffix("'").let { project ->
                    val split = project.split(":")
                    val group = if (split.size == 3) split[1] else split[1]
                    val module = if (split.size == 3) split[2] else split[1]

                    ProjectDependency(
                        group = group,
                        module = module,
                        isAllowed = allowedDependenciesJoined.contains(group)
                    )
                }
            }.toList()

        dependencies.forEach { projectDependency ->
            check(projectDependency.isAllowed) {
                "[${projectModules.find { currentLayer.contains(it.path) }}] - " +
                        "Project dependencies violate clean architecture.\n" +
                        "You are only allowed to depend on ${allowedDeps}.\n" +
                        "You currently depend on $dependencies"
            }
        }
    }

    private fun Project.registerCleanArchitectureCheckTask(
        currentLayer: String,
        allowed: List<ProjectModule>
    ) {
        tasks.register("verifyCleanArchitecture") {
            group = "verification"

            doLast {
                checkCleanDependencies(currentLayer, allowed)
            }
        }

        val syncHookTask = tasks.matching {
            it.name == "prepareKotlinBuildScriptModel"
        }

        if (syncHookTask.isEmpty()) {
            tasks.register("prepareKotlinBuildScriptModel") {
                group = "ide"
                dependsOn("verifyCleanArchitecture")
            }
        } else {
            syncHookTask.configureEach {
                dependsOn("verifyCleanArchitecture")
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
