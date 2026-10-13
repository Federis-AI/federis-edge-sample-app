import groovy.json.JsonSlurper
import java.security.MessageDigest

// Kotlin 2.4 requires R8 >= 9.1.29; AGP 8.13's bundled shrinker predates it.
buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("com.android.tools:r8:9.5.23") }
}
plugins {
    kotlin("jvm") version "2.4.0" apply false
    kotlin("android") version "2.4.0" apply false
    id("com.android.library") version "8.13.0" apply false
    id("com.android.application") version "8.13.0" apply false
}

tasks.register("verifySample") {
    dependsOn(":checks:run", ":app:assembleDebug", ":app:assembleMlkitDebugAndroidTest", ":app:assembleOfflineDebugAndroidTest", ":app:lintMlkitDebug", ":app:lintOfflineDebug", "verifySampleRuntimeDependencies", "verifyBundledSdk", ":app:assembleRelease", ":app:lintMlkitRelease", ":app:lintOfflineRelease")
}
tasks.register("check") { dependsOn("verifySample") }

// Explicit sample-only runtime exceptions; SDK core keeps its independent permissive gate.
tasks.register("writeSampleRuntimeInventory") {
    doLast {
        val coordinates = mutableSetOf<String>()
        for (variant in listOf("offlineDebugRuntimeClasspath", "mlkitDebugRuntimeClasspath")) {
            val graph = project(":app").configurations.getByName(variant).incoming.resolutionResult
            graph.allDependencies.forEach {
                if (it is org.gradle.api.artifacts.result.UnresolvedDependencyResult) throw GradleException("Unresolved sample dependency", it.failure)
            }
            graph.allComponents.forEach {
                val id = it.id
                if (id is org.gradle.api.artifacts.component.ModuleComponentIdentifier) coordinates.add("${id.group}:${id.module}:${id.version}")
            }
        }
        rootProject.file("docs/licenses/sample-runtime-coordinates.txt").writeText(coordinates.sorted().joinToString("\n", postfix = "\n"))
    }
}
tasks.register("verifySampleRuntimeDependencies") {
    doLast {
        val approved = rootProject.file("docs/licenses/sample-runtime-coordinates.txt").readLines().filter { it.isNotBlank() }.toSet()
        for (variant in listOf("offlineDebugRuntimeClasspath", "mlkitDebugRuntimeClasspath")) {
            val graph = project(":app").configurations.getByName(variant).incoming.resolutionResult
            graph.allDependencies.forEach {
                if (it is org.gradle.api.artifacts.result.UnresolvedDependencyResult) throw GradleException("Unresolved sample dependency", it.failure)
            }
            val resolved = graph.allComponents.mapNotNull {
                val id = it.id
                if (id is org.gradle.api.artifacts.component.ModuleComponentIdentifier) "${id.group}:${id.module}:${id.version}" else null
            }.toSet()
            check((resolved - approved).isEmpty()) { "Sample dependencies changed; review runtime exception inventory: ${resolved - approved}" }
        }
    }
}

val verifyBundledSdk = tasks.register("verifyBundledSdk") {
    doLast {
        val sdkRoot = rootProject.file("sdk").toPath().toAbsolutePath().normalize()
        val manifestFile = sdkRoot.resolve("manifest.json").toFile()
        check(manifestFile.isFile && manifestFile.length() < 1_048_576) { "Missing/invalid bundled SDK manifest" }
        val manifest = JsonSlurper().parse(manifestFile) as Map<*, *>
        check(manifest["format"] == 1)
        val files = manifest["files"] as Map<*, *>
        val expectedPaths = files.keys.map { it.toString() }.toSet() + "manifest.json"
        val actualPaths = sdkRoot.toFile().walkTopDown().filter { it.isFile }.map { it.relativeTo(sdkRoot.toFile()).invariantSeparatorsPath }.toSet()
        check(actualPaths == expectedPaths) { "Bundled SDK file inventory changed" }
        for ((relative, expected) in files) {
            val path = sdkRoot.resolve(relative.toString()).normalize()
            check(path.startsWith(sdkRoot) && path.toFile().isFile) { "Invalid SDK artifact path" }
            val digest = MessageDigest.getInstance("SHA-256").digest(path.toFile().readBytes()).joinToString("") { "%02x".format(it) }
            check(digest == expected) { "SDK artifact checksum mismatch: $relative" }
        }
        for (variant in listOf("offlineDebugRuntimeClasspath", "mlkitDebugRuntimeClasspath")) {
            val sdkModules = project(":app").configurations.getByName(variant).incoming.resolutionResult.allComponents.mapNotNull {
                val id = it.id
                if (id is org.gradle.api.artifacts.component.ModuleComponentIdentifier && id.group == "com.federis.edge") "${id.group}:${id.module}:${id.version}" else null
            }.toSet()
            check(sdkModules == setOf("com.federis.edge:core:0.1.0-dev", "com.federis.edge:platform:0.1.0-dev", "com.federis.edge:catalog:0.1.0-dev", "com.federis.edge:rag:0.1.0-dev", "com.federis.edge:vector:0.1.0-dev", "com.federis.edge:litert:0.1.0-litert0.18.0-dev")) { "SDK must resolve packaged Maven artifacts with their transitive core" }
        }
        println("PASS: SDK checksums verified; app resolves binary SDK modules, not source projects")
    }
}
subprojects {
    tasks.configureEach {
        if ((name.startsWith("pre") && name.endsWith("Build")) || name == "compileKotlin") dependsOn(verifyBundledSdk)
    }
}
