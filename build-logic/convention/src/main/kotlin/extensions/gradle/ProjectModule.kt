package extensions.gradle

val projectModules = SpecialLayers.entries

interface ProjectModule {
    val path: String
    val isPackageModule: Boolean
    val allowedProjectDependencies: List<ProjectModule>
}

enum class SpecialLayers(
    override val path: String,
    override val isPackageModule: Boolean,
    override val allowedProjectDependencies: List<ProjectModule>
): ProjectModule {
    Navigation(
        path = ":destinator",
        isPackageModule = false,
        allowedProjectDependencies = listOf()
    )
}
