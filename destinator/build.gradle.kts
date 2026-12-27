import extensions.config.projectConfigs
import extensions.gradle.SpecialLayers
import extensions.gradle.setupCompose
import extensions.gradle.setupNavigation3
import extensions.gradle.setupSerialization
import org.gradle.api.publish.maven.MavenPublication

plugins {
    alias(libs.plugins.carbros.library)
    `maven-publish`
}

moduleSetup {
    setup(SpecialLayers.Navigation)
    setupSerialization()
    setupCompose()
    setupNavigation3()
}

android {
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

tasks.withType<GenerateModuleMetadata>().configureEach {
    enabled = false
}

afterEvaluate {
    val publishingVersion = (System.getenv("GITHUB_REF_NAME") ?: System.getenv("VERSION"))
        ?.removePrefix("v")
        ?: project.findProperty("version")?.toString()?.takeIf { it != "unspecified" }
        ?: projectConfigs.versionName

    publishing {
        publications {
            register<MavenPublication>("release") {
                from(components["release"])
                groupId = "com.github.gery711ko"
                artifactId = "destinator"
                version = publishingVersion
            }
            register<MavenPublication>("dev") {
                from(components["release"])
                groupId = "com.github.gery711ko"
                artifactId = "destinator"
                version = "$publishingVersion-dev"
            }
        }
    }
}
