# Third-party dependencies and license notices

Federis Edge first-party code uses [PolyForm Small Business License 1.0.0](../LICENSE) with [additional personal and independent developer permissions](../ADDITIONAL_PERMISSIONS.md) from AI Arsenal Private Limited (see [LICENSING.md](../LICENSING.md) and [NOTICE](../NOTICE)). Third-party software remains under its respective license. This directory centralizes attribution, version coordinates, upstream references, and integration notes for the upstream SDK dependencies; it does **not** contain vendor library binaries or model weights. The official Gradle wrapper is located at `gradle/wrapper/` in this source snapshot.

## Android SDK dependency inventory

| Coordinate | Version | Pulled by | Declared license / review status |
| :--- | :--- | :--- | :--- |
| `org.jetbrains.kotlin:kotlin-stdlib` | `2.4.0` | All modules | Apache-2.0 declared; includes BSD-3-Clause and BSL-1.0 components. **Exact reviewed BSL component exception approved 3 December 2026**. [Attribution](kotlin-stdlib-NOTICE.md) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core` | `1.10.2` (sample graph `1.11.0`) | `core` / app transitive | [Apache-2.0](https://github.com/Kotlin/kotlinx.coroutines/blob/1.10.2/LICENSE.txt); selects JVM variant |
| `org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm` | `1.10.2` (sample graph `1.11.0`) | `core` / app transitive | [Apache-2.0](https://github.com/Kotlin/kotlinx.coroutines/blob/1.10.2/LICENSE.txt) |
| `org.jetbrains.kotlinx:kotlinx-coroutines-bom` | `1.10.2` (sample graph `1.11.0`) | `core` / app transitive | [Apache-2.0](https://github.com/Kotlin/kotlinx.coroutines/blob/1.10.2/LICENSE.txt); metadata |
| `org.jetbrains:annotations` | `23.0.0` | `core` / Kotlin transitive | [Apache-2.0](https://github.com/JetBrains/java-annotations/blob/23.0.0/LICENSE.txt) |
| `com.google.code.gson:gson` | `2.14.0` | `catalog` (and `assistant` upstream) | [Apache-2.0](https://github.com/google/gson/blob/gson-parent-2.14.0/LICENSE) |
| `com.google.errorprone:error_prone_annotations` | `2.48.0` | `gson` (`catalog`) | [Apache-2.0](https://github.com/google/error-prone/blob/v2.48.0/COPYING) |

Retained license texts in this directory: [Apache-2.0.txt](Apache-2.0.txt), [BSD-3-Clause-ThreeTenBP.txt](BSD-3-Clause-ThreeTenBP.txt), [BSL-1.0.txt](BSL-1.0.txt), [kotlin-guava-LICENSE.txt](kotlin-guava-LICENSE.txt), and [kotlin-gwt-LICENSE.txt](kotlin-gwt-LICENSE.txt). These notices document the reviewed artifacts, not blanket approval of other releases or optional runtimes. Keep applicable upstream notices when redistributing a host application. Project policy remains Apache-2.0/MIT/BSD only unless an exact exception is explicitly authorized; the narrow owner approval applies solely to the pinned Kotlin JVM JAR and reviewed functions in [kotlin-stdlib-NOTICE.md](kotlin-stdlib-NOTICE.md).

## Sample-only runtime dependencies & build tools

- **Sample runtime exceptions (`LiteRT-LM` / optional `ML Kit`):** See [`docs/licenses/device-runtimes.md`](../docs/licenses/device-runtimes.md) and the full resolved graph in [`docs/licenses/sample-runtime-coordinates.txt`](../docs/licenses/sample-runtime-coordinates.txt) (checked on every build by `verifySampleRuntimeDependencies`). `litertlm-android:0.18.0` binary redistribution review remains unresolved; optional ML Kit (`-PenableGeminiNano=true`) is governed by Google ML Kit terms.
- **Build tools:** Official Gradle wrapper `8.14.3` (Apache-2.0, [checksums](https://gradle.org/release-checksums/)), Kotlin Gradle plugin `2.4.0`, Android Gradle Plugin `8.13.0`, build-only R8 `9.5.23`, JDK `17`, Android SDK `36`.
- **Swift (upstream only):** The upstream community SDK also declares Swift 6 / Xcode targets (`iOS 16+`, `macOS 13+`) using Apple system frameworks (`Foundation`, `Security`, `CryptoKit`, `Darwin`); this sample repository builds Android only.

## How to build

See [README.md](../README.md#community-sdk--build-setup) and [THIRD_PARTY.md](../THIRD_PARTY.md). Model weights are never bundled or cleared for redistribution; review exact model terms before downloading or shipping.
