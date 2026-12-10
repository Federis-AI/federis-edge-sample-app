pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
// Federis Edge Community SDK 0.1.0-preview.5 is built separately (federis-edge-community: packages/android, bundleSdk)
// and consumed as an external Maven repository; no SDK binaries are vendored in this checkout.
val sdkLocation = providers.gradleProperty("federisSdkMavenRepo").orElse(providers.environmentVariable("FEDERIS_SDK_MAVEN_REPO")).orNull
    ?: error("Set FEDERIS_SDK_MAVEN_REPO or -PfederisSdkMavenRepo to the federis-edge-community sdk-bundle/maven directory.")
val sdkRepo = file(sdkLocation).canonicalFile
check(sdkRepo.isDirectory && !sdkRepo.toPath().startsWith(rootDir.canonicalFile.toPath())) { "SDK Maven repository must exist outside this sample checkout." }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository { maven { name = "FederisEdgeCommunitySdk"; url = sdkRepo.toURI(); metadataSources { gradleMetadata(); mavenPom() } } }
            filter { includeGroup("com.federis.edge") }
        }
        google(); mavenCentral()
    }
}
rootProject.name = "FederisEdgeSampleApp"
include(":app", ":checks")
