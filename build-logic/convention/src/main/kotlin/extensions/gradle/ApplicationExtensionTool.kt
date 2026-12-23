package extensions.gradle

import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class ApplicationExtensionTool(private val project: Project) {

    private fun Project.includeAllSubprojects() {
        val subProjects = project.rootProject.subprojects.mapNotNull { subProject ->
            if (subProject.path != project.path && subProject.path.startsWith(":build-logic").not()) {
                subProject.path
            } else null
        }
        dependencies {
            subProjects.forEach {
                "implementation"(project(it))
            }
        }
    }

    private fun setup() {
        with(project) {
            includeAllSubprojects()
            setupSerialization()
            setupCompose()
            setupNavigation3()
        }
    }

    init {
        setup()
    }
}
