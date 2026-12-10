plugins { id("com.android.application"); kotlin("android") }
// Optional Gemini Nano (Google ML Kit) adapter, excluded by default. Opt in with -PenableGeminiNano=true.
val geminiNano = providers.gradleProperty("enableGeminiNano").orNull == "true"
android {
    // Network is independent of Gemini Nano: offline (default) has no INTERNET permission; online adds it.
    flavorDimensions += "network"
    productFlavors {
        create("offline") { dimension = "network"; isDefault = true }
        create("online") { dimension = "network" }
    }
    namespace = "com.federis.edge.sample"
    compileSdk = 36
    sourceSets["main"].java.srcDir("src/main/shared/kotlin")
    sourceSets["main"].java.srcDir(if (geminiNano) "src/geminiNano/kotlin" else "src/noGeminiNano/kotlin")
    defaultConfig { testInstrumentationRunner = providers.gradleProperty("deviceInferenceRunner").getOrElse("com.federis.edge.sample.ShowcaseUiChecks"); applicationId = "com.federis.edge.sample"; minSdk = 26; targetSdk = 36; versionCode = 3; versionName = "0.3.0" }
    buildTypes {
        // Side-by-side device testing: never replaces an installed com.federis.edge.sample build.
        getByName("debug") { applicationIdSuffix = ".communityruntime" }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { jvmToolchain(17) }
dependencies {
    implementation("com.federis.edge:platform:0.1.0-preview.5")
    implementation("com.federis.edge:catalog:0.1.0-preview.5")
    implementation("com.federis.edge:rag:0.1.0-preview.5")
    implementation("com.federis.edge:vector:0.1.0-preview.5")
    // App-owned LocalRuntime engine (LiteRtRuntime.kt); the community SDK bundles no inference engine.
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.0")
    if (geminiNano) implementation("com.federis.edge:mlkit:0.1.0-preview.5")
}
