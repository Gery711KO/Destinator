plugins {
    `kotlin-dsl`
    alias(libs.plugins.koin.compiler)
}

group = "com.gery711k.destinator.buildlogic"

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.room.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.koin.gradlePlugin)

    implementation(libs.androidSecrets.gradlePlugin)
    compileOnly(files(libs.javaClass.superclass.protectionDomain.codeSource.location))
}

gradlePlugin {
    plugins {
        PluginStack.entries.forEach { plugin ->
            register(plugin.pluginName) {
                id = plugin.pluginId
                implementationClass = plugin.pluginImplementationClass
            }
        }
    }
}

enum class PluginStack(
    val pluginName: String,
    val pluginId: String,
    val pluginImplementationClass: String,
) {
    AndroidApplication(
        pluginName = "androidApplication",
        pluginId = "carbros.android.application",
        pluginImplementationClass = "AndroidApplicationConventionPlugin"
    ),
    AndroidLibrary(
        pluginName = "androidLibrary",
        pluginId = "carbros.android.library",
        pluginImplementationClass = "AndroidLibraryConventionPlugin"
    ),
    KoinPlugin(
        pluginName = "koinPlugin",
        pluginId = "carbros.android.koin",
        pluginImplementationClass = "AndroidKoinConventionPlugin"
    ),
    SecretsPlugin(
        pluginName = "secretsPlugin",
        pluginId = "carbros.android.secrets",
        pluginImplementationClass = "AndroidSecretsConventionPlugin"
    )
}
