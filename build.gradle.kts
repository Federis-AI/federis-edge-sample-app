import org.gradle.api.artifacts.component.ModuleComponentIdentifier
buildscript {
    repositories { google(); mavenCentral() }
    dependencies { classpath("com.android.tools:r8:9.5.23") }
}
plugins {
    kotlin("jvm") version "2.4.0" apply false
    kotlin("android") version "2.4.0" apply false
    id("com.android.application") version "8.13.0" apply false
}
val verifyPublicDependencies = tasks.register("verifyPublicDependencies") {
    doLast {
        val allowed = rootProject.file("docs/runtime-coordinates.txt").readLines().filter { it.isNotBlank() }.toSet()
        for (variant in listOf("debugRuntimeClasspath", "releaseRuntimeClasspath")) {
            val graph = project(":app").configurations.getByName(variant).incoming.resolutionResult
            graph.allDependencies.forEach { if (it is org.gradle.api.artifacts.result.UnresolvedDependencyResult) throw GradleException("Unresolved dependency", it.failure) }
            val actual = graph.allComponents.mapNotNull { val id = it.id; if (id is ModuleComponentIdentifier) "${id.group}:${id.module}:${id.version}" else null }.toSet()
            check(actual == allowed) { "Public dependency inventory changed: added=${actual - allowed}, missing=${allowed - actual}" }
            check(actual.none { it.contains("litert", true) || it.contains("mlkit", true) || it.contains("play-services", true) })
        }
    }
}
tasks.register("writeRuntimeInventory") {
    doLast {
        val coordinates = project(":app").configurations.getByName("debugRuntimeClasspath").incoming.resolutionResult.allComponents.mapNotNull {
            val id = it.id; if (id is ModuleComponentIdentifier) "${id.group}:${id.module}:${id.version}" else null
        }.toSortedSet()
        rootProject.file("docs/runtime-coordinates.txt").writeText(coordinates.joinToString("\n", postfix="\n"))
    }
}
tasks.register("verifySample") { dependsOn(verifyPublicDependencies, ":checks:run", ":app:assembleDebug", ":app:assembleRelease", ":app:assembleDebugAndroidTest", ":app:lintDebug", ":app:lintRelease") }
tasks.register("check") { dependsOn("verifySample") }
