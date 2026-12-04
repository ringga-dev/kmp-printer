import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.jvm.tasks.Jar
import org.gradle.plugins.signing.SigningExtension

group = project.findProperty("LIB_GROUP")?.toString() ?: "io.github.ringga-dev"
version = project.findProperty("LIB_VERSION")?.toString() ?: "1.0.0"

val rootArtifactId = extra["kmpRootArtifactId"].toString()
val variantPrefix = extra["kmpVariantPrefix"].toString()
val pomName = extra["kmpPomName"].toString()
val pomDesc = extra["kmpPomDescription"].toString()

extensions.configure<PublishingExtension>("publishing") {
    publications.withType(MavenPublication::class.java).configureEach {
        if (!name.startsWith("ios")) {
            artifactId = when (name) {
                "kotlinMultiplatform" -> rootArtifactId
                "androidRelease" -> "${variantPrefix}-android"
                "wasmJs" -> "${variantPrefix}-wasm-js"
                else -> "${variantPrefix}-${name.replaceFirstChar { it.lowercase() }}"
            }
        }

        val javadocJar = tasks.register("${name}JavadocJar", Jar::class.java) {
            archiveClassifier.set("javadoc")
            destinationDirectory.set(layout.buildDirectory.dir("libs/$name"))
            from(project.rootProject.layout.projectDirectory.file("README.md")) {
                rename { "README.md" }
            }
        }
        artifact(javadocJar)

        pom {
            name.set(pomName)
            description.set(pomDesc)
            url.set("https://github.com/ringga-dev/kmp-printer")
            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/licenses/MIT")
                }
            }
            developers {
                developer {
                    id.set("ringga")
                    name.set("Ringga")
                    email.set("ringgadev@gmail.com")
                }
            }
            scm {
                connection.set("scm:git:git://github.com/ringga-dev/kmp-printer.git")
                developerConnection.set("scm:git:ssh://github.com/ringga-dev/kmp-printer.git")
                url.set("https://github.com/ringga-dev/kmp-printer")
            }
        }
    }

    repositories {
        maven {
            name = "LocalRepo"
            url = uri(layout.buildDirectory.dir("repo"))
        }
    }
}

afterEvaluate {
    extensions.configure<PublishingExtension>("publishing") {
        publications.withType(MavenPublication::class.java).forEach { pub ->
            if (!pub.name.startsWith("ios")) {
                pub.artifactId = when (pub.name) {
                    "kotlinMultiplatform" -> rootArtifactId
                    "androidRelease" -> "${variantPrefix}-android"
                    "wasmJs" -> "${variantPrefix}-wasm-js"
                    else -> "${variantPrefix}-${pub.name.replaceFirstChar { it.lowercase() }}"
                }
            }
        }
    }
}

extensions.configure<SigningExtension>("signing") {
    val signingKey = (System.getenv("GPG_SIGNING_KEY") ?: (findProperty("signingKey") as? String))
        ?.takeIf { it.isNotBlank() }
    val signingPassword = (System.getenv("GPG_PASSWORD") ?: (findProperty("signingPassword") as? String))
        ?.takeIf { it.isNotBlank() }
    if (signingKey != null && signingPassword != null) {
        useInMemoryPgpKeys(signingKey, signingPassword)
        sign(extensions.getByType(PublishingExtension::class.java).publications)
    }
}
