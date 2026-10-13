# Android SDK package and binary app integration

The SDK is packaged as a local Maven repository, preserving module boundaries and transitive dependencies. A single loose AAR would omit its core/coroutines dependency metadata. The SDK ships its own classes only; no model weights or vendor native runtime binaries are embedded in these libraries.

| Module | Artifact | Coordinate |
| --- | --- | --- |
| Governance core | JAR | com.federis.edge:core:0.1.0-dev |
| Android secure storage/platform | Release AAR | com.federis.edge:platform:0.1.0-dev |
| Optional Android vector database | Release AAR | com.federis.edge:vector:0.1.0-dev |
| Optional local RAG | JAR | com.federis.edge:rag:0.1.0-dev |
| Optional Hugging Face catalog | JAR | com.federis.edge:catalog:0.1.0-dev |
| Optional cloud broker adapter | JAR | com.federis.edge:cloud:0.1.0-dev |
| Optional LiteRT runtime bridge | Release AAR | com.federis.edge:litert:0.1.0-litert0.18.0-dev |

Every artifact includes Maven POM, Gradle Module Metadata and source archives. Platform/LiteRT AARs include consumer shrinker rules. The optional LiteRT bridge retains vendor JNI/reflection names during shrinking. POM and Gradle metadata retain core/runtime dependencies; core contains no native inference engine or network transport.

## Build, validate and put in the sample app

From the SDK root:

```sh
python3 scripts/package_android_sdk.py --destination ../federis_edge_sample_app/sdk
```

This runs SDK verification, writes to a filesystem repository, validates API classes/dependency metadata/source archives/consumer rules, produces a SHA-256 inventory and installs a staged package in the app. Existing managed packages are checked for unexpected/local changes before replacement, with backup restoration if installation fails. Nothing uploads to Maven Central, GitHub Packages or an external server.

Outputs:

- `packages/android/build/federis-edge-android-sdk-0.1.0-dev.zip`
- `packages/android/build/sdk-bundle/`
- `../federis_edge_sample_app/sdk/`

## Add to a host app

Copy the complete `sdk/` folder. In the host Gradle settings:

```kotlin
repositories {
    exclusiveContent {
        forRepository { maven { url = uri("sdk/maven") } }
        filter { includeGroup("com.federis.edge") }
    }
    google()
    mavenCentral()
}
```

Then use normal dependencies:

```kotlin
implementation("com.federis.edge:platform:0.1.0-dev")
// Optional explicit model discovery/provisioning:
implementation("com.federis.edge:catalog:0.1.0-dev")
// Optional host-local inference adapter:
implementation("com.federis.edge:litert:0.1.0-litert0.18.0-dev")
// Optional cloud broker transport:
implementation("com.federis.edge:cloud:0.1.0-dev")
```

The sample uses only packaged artifacts. Its exclusive repository prevents accidental SDK resolution elsewhere; the SHA-256 gate rejects changed/missing/extra bundle files before compilation, and confirms that app dependencies are Maven modules rather than source projects. The app's 24 governance scenarios execute against the binary core JAR. After updating a mutable development bundle, use `./gradlew --refresh-dependencies verifySample` to invalidate cached metadata.

## Consumer toolchain and limits

JDK 17, Kotlin 2.4.0, Android compile SDK 36 and minimum API 26. Kotlin 2.4 requires compatible D8/R8: the sample keeps AGP 8.13.0 and pins build-only R8 9.5.23, exceeding the documented minimum 9.1.29. This avoids metadata parsing warnings in minified consumers. See [Google's compatibility requirements](https://developer.android.com/build/kotlin-support).

Core/platform require only reviewed permissive runtime dependencies. The optional native LiteRT and ML Kit sample development exceptions remain documented; bundle creation does not clear native redistribution licensing or select a release license for SDK source. Dependencies resolve separately through their Maven metadata and need to be cached before an offline build. API/bytecode/consumer builds establish development integration readiness, not device inference compatibility, production policy authority, universal guard coverage or a public release certification.

For governed document retrieval, add `implementation("com.federis.edge:rag:0.1.0-dev")`. The module retains core dependencies; supply the local embedding runtime/model separately. See [Local RAG](LOCAL_RAG.md).

For managed encrypted persistence, add `implementation("com.federis.edge:vector:0.1.0-dev")`. The Android OS supplies SQLite; no database engine download is required. See [vector database guide](LOCAL_VECTOR_DATABASE.md).
