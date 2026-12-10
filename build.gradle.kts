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
    dependsOn(":checks:run", ":app:assembleDebug", ":app:assembleOnlineDebugAndroidTest", ":app:assembleOfflineDebugAndroidTest", ":app:lintOnlineDebug", ":app:lintOfflineDebug", "verifySampleRuntimeDependencies", "verifyCommunitySdk", ":app:assembleRelease", ":app:lintOnlineRelease", ":app:lintOfflineRelease")
}
tasks.register("check") { dependsOn("verifySample") }

// Explicit sample-only runtime exceptions; SDK core keeps its independent permissive gate.
tasks.register("writeSampleRuntimeInventory") {
    doLast {
        val coordinates = mutableSetOf<String>()
        for (variant in listOf("offlineDebugRuntimeClasspath", "onlineDebugRuntimeClasspath")) {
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
        for (variant in listOf("offlineDebugRuntimeClasspath", "onlineDebugRuntimeClasspath")) {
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

val verifyCommunitySdk = tasks.register("verifyCommunitySdk") {
    doLast {
        val geminiNano = providers.gradleProperty("enableGeminiNano").orNull == "true"
        val expected = (setOf("core", "platform", "catalog", "rag", "vector") + if (geminiNano) setOf("mlkit") else emptySet()).map { "com.federis.edge:$it:0.1.0-preview.5" }.toSet()
        for (variant in listOf("offlineDebugRuntimeClasspath", "onlineDebugRuntimeClasspath")) {
            val sdkModules = project(":app").configurations.getByName(variant).incoming.resolutionResult.allComponents.mapNotNull {
                val id = it.id
                if (id is org.gradle.api.artifacts.component.ModuleComponentIdentifier && id.group == "com.federis.edge") "${id.group}:${id.module}:${id.version}" else null
            }.toSet()
            check(sdkModules == expected) { "App must resolve exactly the external community SDK 0.1.0-preview.5 modules: $sdkModules" }
        }
        println("PASS: app resolves external community SDK 0.1.0-preview.5 binary modules")
    }
}
subprojects {
    tasks.configureEach {
        if ((name.startsWith("pre") && name.endsWith("Build")) || name == "compileKotlin") dependsOn(verifyCommunitySdk)
    }
}
