plugins { id("com.android.application"); kotlin("android") }
check(!providers.gradleProperty("enableGgufDevelopment").isPresent && !providers.gradleProperty("enableSmsInbox").isPresent) { "Private development flags are not supported in the public sample" }
val factory = providers.gradleProperty("localRuntimeFactory").orElse("").get()
check(factory.isEmpty() || factory.matches(Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+")))
android {
    namespace = "com.federis.edge.sample"
    compileSdk = 36
    buildFeatures { buildConfig = true }
    defaultConfig {
        applicationId = "com.federis.edge.sample.community"
        minSdk = 26; targetSdk = 36; versionCode = 9; versionName = "0.7.0-preview.1"
        testInstrumentationRunner = "com.federis.edge.sample.PublicUiChecks"
        buildConfigField("boolean", "SMS_INBOX_ENABLED", "false")
        buildConfigField("String", "LOCAL_RUNTIME_FACTORY", "\"$factory\"")
    }
    sourceSets["main"].java.srcDir("src/main/shared/kotlin")
    buildTypes { getByName("release") { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
if (factory.isNotEmpty()) gradle.taskGraph.whenReady { check(allTasks.none { it.project == project && it.name.contains("Release", true) }) { "Host runtime integration is debug-only until separately reviewed for distribution" } }
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.federis.edge:platform:0.1.0-preview.5")
    implementation("com.federis.edge:cloud:0.1.0-preview.5")
    implementation("com.federis.edge:catalog:0.1.0-preview.5")
    implementation("com.federis.edge:rag:0.1.0-preview.5")
    implementation("com.federis.edge:vector:0.1.0-preview.5")
    implementation("com.federis.edge:assistant:0.1.0-preview.5")
}
