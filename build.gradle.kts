plugins {
    kotlin("jvm") version "2.4.0" apply false
    kotlin("android") version "2.4.0" apply false
    id("com.android.library") version "8.13.0" apply false
    id("com.android.application") version "8.13.0" apply false
}

tasks.register("verifySample") {
    dependsOn(":checks:run", ":app:assembleDebug", ":app:assembleMlkitDebugAndroidTest", ":app:assembleOfflineDebugAndroidTest", ":app:lintMlkitDebug", ":app:lintOfflineDebug", "verifySampleRuntimeDependencies")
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
