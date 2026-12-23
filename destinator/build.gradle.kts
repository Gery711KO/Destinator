
import com.android.build.api.dsl.LibraryExtension
import extensions.config.projectConfigs
import extensions.gradle.SpecialLayers
import extensions.gradle.setupCompose
import extensions.gradle.setupNavigation3
import extensions.gradle.setupSerialization
import org.gradle.api.publish.PublishingExtension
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

extensions.getByType<LibraryExtension>().apply {
    publishing {
        singleVariant("release") {
            withSourcesJar()
            withJavadocJar()
        }
    }
}

afterEvaluate {
    configure<PublishingExtension> {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])

                groupId = "com.gery711k"
                artifactId = "destinator"
                version = System.getenv("GITHUB_REF_NAME")
                    ?: projectConfigs.versionName
            }
        }
        repositories {
            maven {
                name = "GitHubPackages"
                url = uri("https://maven.pkg.github.com/${System.getenv("GITHUB_REPOSITORY") ?: "gery711k/Destinator"}")
                credentials {
                    username =  providers.gradleProperty("GRP_USER").orNull
                        ?: System.getenv("GITHUB_ACTOR") ?: ""

                    password = providers.gradleProperty("GRP_KEY").orNull
                        ?: System.getenv("GITHUB_TOKEN") ?: ""
                }
            }
        }
    }
}
