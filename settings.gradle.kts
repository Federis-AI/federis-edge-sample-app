pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        exclusiveContent {
            forRepository { maven { name = "BundledFederisSdk"; url = uri("sdk/maven"); metadataSources { gradleMetadata(); mavenPom() } } }
            filter { includeGroup("com.federis.edge") }
        }
        google(); mavenCentral()
    }
}
rootProject.name = "FederisEdgeSampleApp"
include(":app", ":checks")
