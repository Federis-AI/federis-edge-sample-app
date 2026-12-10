pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
val sdkLocation = providers.gradleProperty("federisSdkMavenRepo").orElse(providers.environmentVariable("FEDERIS_SDK_MAVEN_REPO")).orNull
    ?: error("Obtain Federis Edge Community SDK separately; set FEDERIS_SDK_MAVEN_REPO or -PfederisSdkMavenRepo. See docs/SDK_SETUP.md.")
val sdkRepo = file(sdkLocation).canonicalFile
check(sdkRepo.isDirectory && !sdkRepo.toPath().startsWith(rootDir.canonicalFile.toPath())) { "SDK Maven repository must exist outside this sample checkout. No SDK is bundled here." }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository { maven { name = "ExternalPublicCommunitySdk"; url = sdkRepo.toURI(); metadataSources { gradleMetadata(); mavenPom() } } }
            filter { includeGroup("com.federis.edge") }
        }
        google(); mavenCentral()
    }
}
rootProject.name = "FederisEdgeCommunitySample"
include(":app", ":checks")
