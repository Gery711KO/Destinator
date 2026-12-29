import extensions.config.projectConfigs
import extensions.gradle.SpecialLayers
import extensions.gradle.setupComposeCompiler
import extensions.gradle.setupSerialization
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.carbros.library)
    `maven-publish`
    signing
}

moduleSetup {
    setup(SpecialLayers.Navigation)
    setupSerialization()
    setupComposeCompiler()
}

// Everything here ends up in the apps that use the library.
dependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.bundles.test)
}

android {
    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

// Make lib backward compatible with kotlin 2.0.21 or higher consumers
kotlin {
    coreLibrariesVersion = "2.0.21"

    compilerOptions {
        languageVersion.set(KotlinVersion.KOTLIN_2_0)
        apiVersion.set(KotlinVersion.KOTLIN_2_0)
        jvmTarget.set(JvmTarget.JVM_11)
        freeCompilerArgs.add("-Xannotations-in-metadata=false")
    }
}

afterEvaluate {
    publishing {
        publications {
            createMavenPublication("release")
            createMavenPublication("dev", "-dev")
        }
        repositories {
            maven {
                name = "staging"
                url = layout.buildDirectory.dir("staging-repo").get().asFile.toURI()
            }
        }
    }

    signing {
        val signingKey = System.getenv("SIGNING_KEY")
        val signingPassword = System.getenv("SIGNING_PASSWORD")
        if (!signingKey.isNullOrBlank() && !signingPassword.isNullOrBlank()) {
            useInMemoryPgpKeys(signingKey, signingPassword)
        }
        sign(publishing.publications["release"])
    }
}

private fun PublicationContainer.createMavenPublication(type: String, versionSuffix: String = "") {
    register<MavenPublication>(type) {
        groupId = "io.github.gery711ko"
        artifactId = "destinator"
        version = (System.getenv("GITHUB_REF_NAME") ?: projectConfigs.versionName) + versionSuffix

        afterEvaluate {
            from(components["release"])
        }

        pom {
            name.set("Destinator")
            description.set("Navigation library for Android and Jetpack Compose")
            url.set("https://github.com/Gery711KO/Destinator")
            inceptionYear.set("2026")
            licenses {
                license {
                    name.set("The Apache License, Version 2.0")
                    url.set("https://apache.org/licenses/LICENSE-2.0.txt")
                    distribution.set("repo")
                }
            }
            developers {
                developer {
                    id.set("Gery711KO")
                    name.set("Kocsis Gergő")
                    url.set("https://github.com/Gery711KO/")
                }
            }
            scm {
                connection.set("scm:git:git://github.com/Gery711KO/Destinator.git")
                developerConnection.set("scm:git:ssh://git@github.com:Gery711KO/Destinator.git")
                url.set("https://github.com/Gery711KO/Destinator")
            }
        }
    }
}
