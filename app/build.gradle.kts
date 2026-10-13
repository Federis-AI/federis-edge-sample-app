plugins { id("com.android.application"); kotlin("android") }
android {
    flavorDimensions += "runtime"
    productFlavors { create("offline") { dimension = "runtime" }; create("mlkit") { dimension = "runtime" } }
    namespace = "com.federis.edge.sample"
    compileSdk = 36
    sourceSets["main"].java.srcDir("src/main/shared/kotlin")
    defaultConfig { testInstrumentationRunner = providers.gradleProperty("deviceInferenceRunner").getOrElse("com.federis.edge.sample.ShowcaseUiChecks"); applicationId = "com.federis.edge.sample"; minSdk = 26; targetSdk = 36; versionCode = 3; versionName = "0.3.0" }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { jvmToolchain(17) }
dependencies { implementation("com.federis.edge:platform:0.1.0-dev"); implementation("com.federis.edge:catalog:0.1.0-dev"); implementation("com.federis.edge:rag:0.1.0-dev"); implementation("com.federis.edge:vector:0.1.0-dev"); implementation("com.federis.edge:litert:0.1.0-litert0.18.0-dev"); add("mlkitImplementation", "com.google.mlkit:genai-prompt:1.0.0-beta4") }
