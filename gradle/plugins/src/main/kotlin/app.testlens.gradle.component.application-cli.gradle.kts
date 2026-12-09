import app.testlens.gradle.tasks.GenerateModelReflectionConfig
import kotlin.text.Charsets.UTF_8
import org.graalvm.buildtools.gradle.tasks.BuildNativeImageTask
import org.graalvm.buildtools.gradle.tasks.GenerateResourcesConfigFile

plugins {
    id("app.testlens.gradle.base.build-parameters")
    id("app.testlens.gradle.base.dependency-rules")
    id("app.testlens.gradle.base.lifecycle")
    id("app.testlens.gradle.check.dependencies")
    id("app.testlens.gradle.check.error-prone")
    id("app.testlens.gradle.check.format-base")
    id("app.testlens.gradle.check.format-gradle")
    id("app.testlens.gradle.check.format-java")
    id("app.testlens.gradle.check.javac-lint")
    id("app.testlens.gradle.feature.java-compile")
    id("app.testlens.gradle.feature.release")
    id("app.testlens.gradle.feature.test")
    id("application")
    id("org.openapi.generator")
    id("org.graalvm.buildtools.native")
}

val generateVersionFile = tasks.register("generateVersionFile") {
    inputs.property("version", provider { version })
    outputs.dir(layout.buildDirectory.dir("generated/version-file"))
    doFirst {
        outputs.files.singleFile.resolve("version.txt")
            .writeText(inputs.properties["version"] as String)
    }
}

sourceSets {
    main {
        resources.srcDir(generateVersionFile)
    }
}

// Pre-compiled accessors of the build-parameters plugin are only available to build scripts of
// the root build, so convention plugins have to fall back to the raw Gradle property. Values must
// mirror the 'api' parameter in the plugins build. If the parameter is not set, the client is
// generated from the checked-in spec snapshot in the 'specs' directory.
val api = providers.gradleProperty("api").orNull
val stableUri = "https://api.testlens.app/v1/openapi"
val specSnapshot = layout.projectDirectory.file("specs/openapi-stable.json")
val specUri =
    api?.let {
        when (it) {
            "stable" -> stableUri
            "dev" -> "$stableUri/dev"
            "local" -> "http://localhost:8080/v1/openapi/dev"
            else -> throw GradleException("Invalid value '$it' for build parameter 'api' (expected one of: stable, dev, local)")
        }
    }

val downloadOpenApiSpec =
    if (specUri == null) {
        null
    } else {
        tasks.register("downloadOpenApiSpec") {
            inputs.property("uri", specUri)
            val specFile = layout.buildDirectory.file("openapi-spec.yml")
            outputs.file(specFile)
            outputs.upToDateWhen { false } // depends on remote URL
            // the local API is served over plain http, which needs an explicit opt-in for insecure protocols
            val resource =
                when (api) {
                    "local" -> resources.text.fromInsecureUri(specUri)
                    else -> resources.text.fromUri(specUri)
                }
            doFirst {
                specFile.get().asFile.writer(UTF_8).use {
                    resource.asReader().copyTo(it)
                }
            }
        }
    }

val syncOpenApiSpec =
    tasks.register("syncOpenApiSpec") {
        description = "Downloads the stable OpenAPI spec and updates the checked-in snapshot"
        inputs.property("uri", stableUri)
        val snapshot = specSnapshot.asFile
        outputs.file(snapshot)
        outputs.upToDateWhen { false } // depends on remote URL
        val resource = resources.text.fromUri(stableUri)
        doFirst {
            snapshot.writer(UTF_8).use {
                resource.asReader().copyTo(it)
            }
        }
    }

val checkOpenApiSpec =
    tasks.register("checkOpenApiSpec") {
        description = "Verifies that the checked-in OpenAPI spec snapshot matches the currently deployed stable spec"
        val snapshot = specSnapshot.asFile
        inputs.file(snapshot)
        val resource = resources.text.fromUri(stableUri)
        doLast {
            val live = resource.asReader().use { it.readText() }
            if (live != snapshot.readText()) {
                throw GradleException(
                    "The checked-in OpenAPI spec snapshot is out of date with the deployed stable API. " +
                        "Run './gradlew syncOpenApiSpec' and commit the updated 'specs/openapi-stable.json'."
                )
            }
        }
    }

openApiGenerate {
    generatorName = "java"
    library = "native"
    if (downloadOpenApiSpec != null) {
        inputSpec.fileProvider(downloadOpenApiSpec.map { it.outputs.files.singleFile })
    } else {
        inputSpec.set(specSnapshot)
    }
    outputDir = layout.buildDirectory.dir("generated/openapi")
    invokerPackage = "app.testlens.cli.client"
    apiPackage = "app.testlens.cli.client.api"
    modelPackage = "app.testlens.cli.client.model"
    configOptions =
        mapOf(
            "useJakartaEe" to "true",
            "openApiNullable" to "false",
            "hideGenerationTimestamp" to "true",
            "useJackson3" to "true",
            "useJspecify" to "true",
        )
    globalProperties =
        mapOf("apiDocs" to "false", "apiTests" to "false", "modelDocs" to "false", "modelTests" to "false")
    quiet = true
}

tasks.compileJava {
    // namespace for Picocli's annotation processor
    options.compilerArgs.add("-Aproject=app.testlens.cli")
}

val generateModelReflectionConfig =
    tasks.register<GenerateModelReflectionConfig>("generateModelReflectionConfig") {
        modelPackage = openApiGenerate.modelPackage
        sourceDirectory = tasks.openApiGenerate.flatMap { it.outputDir.dir("src/main/java") }
        outputDir = layout.buildDirectory.dir("generated/native")
        namespace = "app.testlens.cli"
    }

sourceSets.main {
    java.srcDir(tasks.openApiGenerate.flatMap { it.outputDir.dir("src/main/java") })
    resources.srcDir(generateModelReflectionConfig.flatMap { it.outputDir })
}

graalvmNative {
    metadataRepository { enabled = true }
    toolchainDetection = true
    binaries {
        named("main") {
            imageName = "testlens"
            javaLauncher = javaToolchains.launcherFor {
                nativeImageCapable = true
                languageVersion = java.toolchain.languageVersion
            }
            buildArgs.add("-Os")
            // TamboUI's Panama backend talks to the terminal via FFM downcalls
            buildArgs.addAll(
                "-H:+UnlockExperimentalVMOptions",
                "-H:+ForeignAPISupport",
                // TamboUI closes the terminal with Arena.ofShared()
                "-H:+SharedArenaSupport",
                "-H:-UnlockExperimentalVMOptions",
                // native-image puts the application on the class path
                "--enable-native-access=ALL-UNNAMED",
                // see https://tamboui.dev/docs/main/developer-guide.html#native-image-support
                "--enable-monitoring=jfr",
            )
        }
    }
}

tasks.withType<GenerateResourcesConfigFile>().configureEach {
    notCompatibleWithConfigurationCache("https://github.com/graalvm/native-build-tools/issues/477")
}

tasks.withType<BuildNativeImageTask>().configureEach {
    notCompatibleWithConfigurationCache("https://github.com/graalvm/native-build-tools/issues/477")
}
