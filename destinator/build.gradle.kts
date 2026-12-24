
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
    id("org.jetbrains.dokka") version "1.9.20"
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
        }
    }
}

val dokkaJavadocJar = tasks.register<Jar>("dokkaJavadocJar") {
    dependsOn("dokkaJavadoc")
    archiveClassifier.set("javadoc")
    from(tasks.named("dokkaJavadoc"))
}

afterEvaluate {
    configure<PublishingExtension> {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])
                artifact(tasks.named("dokkaJavadocJar"))

                groupId = "com.github.gery711k"
                artifactId = "destinator"
                version = System.getenv("GITHUB_REF_NAME")
                    ?: projectConfigs.versionName
            }
        }
    }
}
