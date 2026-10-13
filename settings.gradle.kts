pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral() } }
rootProject.name = "FederisEdgeSampleApp"
include(":app", ":checks")
// Defaults to the sibling SDK checkout. Override with -PfederisSdkDir=/path/to/packages/android.
includeBuild(providers.gradleProperty("federisSdkDir").getOrElse("../federis_edge/packages/android"))
