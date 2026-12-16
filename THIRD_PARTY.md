# Third-Party Dependencies & Inventory

This sample repository keeps third-party surface area audited and bundles **no** SDK binaries (`0.1.0`) or model weights in Git.

## Resolved Dependency Inventory

- **Sample dependency graph:** The complete resolved runtime graph for `offline` and `online` builds is pinned in [`docs/licenses/sample-runtime-coordinates.txt`](docs/licenses/sample-runtime-coordinates.txt) and enforced on every build by Gradle's `verifySampleRuntimeDependencies` and `verifyCommunitySdk` tasks.
- **External Federis Edge SDK (`0.1.0`):** Modules (`core`, `platform`, `catalog`, `rag`, `vector`, plus optional `mlkit` only when `-PenableGeminiNano=true`) are resolved from an external `FEDERIS_SDK_MAVEN_REPO` directory outside this tree and retain their PolyForm/additional grants and `third-party/` notices.

## Reviewed Upstream Core vs. Sample Runtime Exceptions

- **Upstream SDK core runtime deps (reviewed in [`third-party/README.md`](third-party/README.md)):**
  - `org.jetbrains.kotlin:kotlin-stdlib:2.4.0` (Apache-2.0 declared; includes BSD-3-Clause and narrow reviewed BSL-1.0 JVM components — see [`third-party/kotlin-stdlib-NOTICE.md`](third-party/kotlin-stdlib-NOTICE.md) and [`release-policy.json`](release-policy.json))
  - `org.jetbrains.kotlinx:kotlinx-coroutines-{core,core-jvm,bom}` (Apache-2.0)
  - `org.jetbrains:annotations:23.0.0` (Apache-2.0), `com.google.code.gson:gson:2.14.0` (Apache-2.0), `com.google.errorprone:error_prone_annotations:2.48.0` (Apache-2.0)
- **Sample-only runtime dependencies (see [`docs/licenses/device-runtimes.md`](docs/licenses/device-runtimes.md)):**
  - `com.google.ai.edge.litertlm:litertlm-android:0.18.0` — app-owned `LocalRuntime` engine; native redistribution review remains unresolved (development sample builds only).
  - Optional `com.google.mlkit:genai-prompt:1.0.0-beta4` + Google Play services — excluded by default; included only with `-PenableGeminiNano=true` under Google ML Kit Terms of Service.
  - AndroidX, Guava, Coroutines `1.11.0`, `litertlm` / Hub support transitives listed in [`docs/licenses/sample-runtime-coordinates.txt`](docs/licenses/sample-runtime-coordinates.txt).

## Build Tools & Wrapper

- Official Gradle wrapper `8.14.3` (`distributionSha256Sum` pinned in `gradle/wrapper/gradle-wrapper.properties`), Kotlin Gradle plugin `2.4.0`, Android Gradle Plugin `8.13.0`, build-only R8 `9.5.23`, JDK `17`, and Android SDK `36` (`minSdk = 26`, `targetSdk = 36`).
- No model weights are bundled or cleared for redistribution; host apps must review exact model licenses independently before downloading or shipping.
