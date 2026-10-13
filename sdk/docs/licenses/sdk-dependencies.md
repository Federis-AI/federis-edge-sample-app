# Dependency review — Android development SDK

Reviewed 2026-10-12. Core/platform/cloud runtime resolution contains only the dependencies below. Optional sample/runtime modules use explicit development-only exceptions described separately. The build verifies this allowlist and fails on additional runtime artifacts. This is an inventory for the current development build, not publication or model-license clearance.

| Runtime artifact | Version | License evidence |
| --- | --- | --- |
| Kotlin standard library | 2.4.0 | Apache-2.0 — [versioned Kotlin license](https://github.com/JetBrains/kotlin/blob/v2.4.0/license/LICENSE.txt) |
| kotlinx-coroutines-core-jvm | 1.10.2 | Apache-2.0 — [versioned coroutines license](https://github.com/Kotlin/kotlinx.coroutines/blob/1.10.2/LICENSE.txt); cached Maven POM also declares Apache-2.0 |
| JetBrains annotations | 23.0.0 | Apache-2.0 — [versioned annotations license](https://github.com/JetBrains/java-annotations/blob/23.0.0/LICENSE.txt) |

The coroutines core coordinate and BOM select the JVM artifact; the BOM has no runtime bytecode. Android cryptography, Keystore, filesystem and HTTPS implementations are platform APIs, not vendored dependencies. Core/platform/cloud have no model weights, bundled inference runtimes, server components, JUnit or telemetry libraries. The separately versioned LiteRT adapter and optional ML Kit sample flavor resolve model runtimes and Google service dependencies; see [exact exception/inventory review](../../../docs/licenses/device-runtimes.md). No model weights are bundled in either sample APK.

Build tooling is separate: Kotlin Gradle plugins 2.4.0, Android Gradle Plugin 8.13.0 and Gradle 8.14.3. Gradle wrapper files were copied unchanged from the existing local Android project. [Gradle build-tool licensing](https://docs.gradle.org/current/userguide/licenses.html) describes its Apache-2.0 source license; build-tool/transitive components are not shipped inside the SDK. Google SDK tool licenses were already present locally; no new SDK terms were accepted.

Local AAR/JAR outputs do not embed their external dependencies. Consumers must resolve the approved artifacts and retain their upstream notices when redistributing an application. The repository owner still needs to choose the Federis Edge release license. No package publication is configured or authorized by this build.

Sample build-only R8 9.5.23 is pinned for Kotlin 2.4 metadata support. Its Google Maven POM declares BSD/Apache licenses; it is not a distributable SDK or app runtime dependency. SDK bundle publications retain dependencies rather than embedding them. Local bundle creation is configured; no external registry publishing is configured.

## Optional catalog (2026-10-13)

The separately packaged catalog adds Gson 2.14.0 and its error_prone_annotations 2.48.0 runtime annotation artifact. Cached versioned Maven POMs declare Apache-2.0; Gson source licensing is at https://github.com/google/gson/blob/main/LICENSE . These are the same reviewed versions already present in the sample runtime inventory. The catalog has its own allowlist extension; core/platform/cloud still reject these extra dependencies. No Hugging Face client library, inference engine, model weights or telemetry dependency is introduced. Host device profiling uses Android/platform and optional public filesystem observations without new permissions.

## Local RAG (2026-10-13)

The optional `rag` module adds no third-party dependencies; it retains core and the same reviewed Kotlin/coroutines runtime allowlist. Model/tokenizer engines and document parsers are supplied and reviewed separately by the host.

## Local vector database (2026-10-13)

Optional `vector` uses Android platform SQLite and the existing platform Keystore adapter. It adds no third-party runtime dependency and distributes no SQLite binary/extension. The Android OS supplies these platform APIs; no new license exception or bundled model is introduced.
