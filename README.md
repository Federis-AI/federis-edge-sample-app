<div align="center">

<h1>Federis Edge Android Sample</h1>

<p>
  <strong>Native Android showcase demonstrating fail-closed local AI governance with <a href="https://github.com/Federis-AI/federis-edge-community">Federis Edge Community</a></strong>
</p>

<p>
  <a href="https://github.com/Federis-AI/federis-edge-community/releases/tag/0.1.0"><img src="https://img.shields.io/badge/SDK-0.1.0-00D1FF?style=for-the-badge" alt="Federis Edge SDK 0.1.0" /></a>&nbsp;&nbsp;<a href="LICENSE"><img src="https://img.shields.io/badge/Sample-0.7.0-0A84FF?style=for-the-badge" alt="Sample 0.7.0" /></a>&nbsp;&nbsp;<a href="docs/ARCHITECTURE.md"><img src="https://img.shields.io/badge/Android-API%2026%2B%20%E2%86%92%2036-34A853?style=for-the-badge&logo=android&logoColor=white" alt="Android API 26+ to 36" /></a>
</p>

</div>

---

**Federis Edge Android Sample** (`0.7.0`) demonstrates governed on-device AI in a native Android app consuming external artifacts from **[Federis-AI/federis-edge-community](https://github.com/Federis-AI/federis-edge-community)** (`0.1.0`). Fresh builds ship **zero bundled model weights, zero provider secrets, and zero network permissions by default (`offline` flavor)**—inference stays denied until you import or pull an independently reviewed **LiteRT-LM (`.litertlm`)** model or opt into **Gemini Nano**.

---

## App screens & capabilities

- **Models (`ModelCatalogScreen`):**
  - **Device-aware Hugging Face search (`online` flavor):** Hardware/RAM inspection, bounded memory-bandwidth calibration (`DevicePerformance`), explicit Hub consent toggle + optional Keystore-protected Hub token (`HubTokenStore`), segmented **Device fit | All** filter (`ModelRecommender`), tier pills, and SHA-256 verified downloads.
  - **Private model import & automatic discovery:** Import any `.litertlm` file (up to 8 GiB, streaming copy into `noBackupFilesDir` + SHA-256 fingerprint) or pick a subfolder for single-model discovery; run CPU (4 threads, 4096 context, 256 max output tokens) or GPU.
  - **Local encrypted vector DB:** Install/open app-private SQLite vector collections (`VectorDb`), inspect counts, verify integrity, compact, or wipe collections (`com.federis.edge:vector`).
- **Tools (`EverydayTool`):** Six bounded local text workflows (**Reply helper**, **Improve my writing**, **Summarise text**, **Translate**, **Meal ideas**, **Plan my day**) bounded to 1,600 UTF-8 bytes input / 2,048 bytes full prompt through `ShowcaseController.run(APPROVED, request)`.
- **Policy & guardrail examples (`GovernanceExample`):** Interactive 7-case gallery (**Block a demo secret**, **Hide a demo email**, **Block a phrase in output**, **Public data only**, **Assistant purpose only**, **Short requests only**, **Keep inference local**) plus custom session policy/guardrail authoring (`Create policies and guardrails`).
- **Audit:** Consented read-only encrypted audit metadata inspector (excludes prompts and answers).
- **Try SDK:** Direct governed invocation against the active loaded model route (`local`, `catalog`, or `nano`).

---

## Community SDK & build setup

### Prerequisites
- **JDK 17**, **Kotlin 2.4.0** (pinned), **Gradle 8.14.3** wrapper, **Android SDK 36** (`minSdk = 26`)
- A separate local checkout of [Federis-AI/federis-edge-community](https://github.com/Federis-AI/federis-edge-community) (`0.1.0` tag)

### Build the SDK bundle & verify the sample

```sh
# 1. Build the external 0.1.0 SDK Maven repository
cd ../federis-edge-community/packages/android
./gradlew -PfederisDeveloperPreview=true bundleSdk
export FEDERIS_SDK_MAVEN_REPO="$PWD/build/0.1.0/sdk-bundle/maven"

# 2. Verify and build the sample app
cd ../../../federis-edge-sample-app
./gradlew verifySample
```

*(You can pass `-PfederisSdkMavenRepo=/path/to/sdk-bundle/maven` instead of setting `FEDERIS_SDK_MAVEN_REPO`. `FEDERIS_SDK_MAVEN_REPO` must resolve outside `federis-edge-sample-app`.)*

`./gradlew verifySample` verifies that the app resolves the external `0.1.0` SDK modules (`verifyCommunitySdk`), validates the dependency allowlist (`verifySampleRuntimeDependencies`), executes `40` JVM governance checks (`:checks:run`), builds `offline`/`online` debug and instrumentation APKs plus minified release APKs, and runs Android lint. R8 `9.5.23` is pinned on the buildscript classpath for Kotlin 2.4 metadata compatibility.

### Install variants on a device

```sh
./gradlew :app:installOfflineDebug                         # Default: no INTERNET permission, no ML Kit
./gradlew :app:installOnlineDebug                          # Adds INTERNET permission for Hugging Face search/downloads
./gradlew -PenableGeminiNano=true verifySample             # Opt-in ML Kit Gemini Nano adapter (requires :mlkit)
./gradlew -PenableGeminiNano=true :app:installOnlineDebug  # Online + Gemini Nano
```

---

## Local runtime architecture (`LiteRtRuntime` & flavors)

The community SDK (`0.1.0`) bundles no native engine or weights. This sample integrates **LiteRT-LM (`litertlm-android:0.18.0`)** in app code:

- **[LiteRtRuntime.kt](app/src/main/kotlin/com/federis/edge/LiteRtRuntime.kt):** Implements `LoadedDeviceRuntime` (`ManagedLocalRuntime`, extending SDK `LocalRuntime` + `close()`) and `LiteRtRuntime.loader(cacheDir)` (`LocalModelLoader` passed to `ModelProvisioner.configureModel`), honoring cancellation, deadlines, and `OutputSink`.
- **Network flavors (`offline` / `online`):** `offline` (default) strips `INTERNET` from the merged manifest; `online` enables Hugging Face catalog access only after explicit in-app checkbox consent.
- **Optional Gemini Nano (`-PenableGeminiNano=true`):** Excluded by default (`src/noGeminiNano`). When enabled, uses the held-out optional `com.federis.edge:mlkit:0.1.0` adapter (maintained on `feat/mlkit-gemini-nano-adapter` in `federis-edge-community`, excluded from the default `0.1.0` runtime-independent bundle). Google ML Kit terms apply; see [docs/licenses/device-runtimes.md](docs/licenses/device-runtimes.md) and [Google ML Kit terms](https://developers.google.com/ml-kit/terms).
- **Local RAG note:** The app includes `com.federis.edge:rag:0.1.0` and `com.federis.edge:vector:0.1.0` with a vector DB management UI; end-to-end RAG QA requires an independently supplied local embedding adapter.

---

## Image-generation benchmark status

SD 1.5 / SD-Turbo feasibility is tracked in [docs/adr/0002-image-generation-benchmark.md](docs/adr/0002-image-generation-benchmark.md). No image model is integrated in the app yet (pending transitive license review in `docs/licenses/image-runtime-review.json` and physical benchmark runs).

---

## Validation boundary & known limits

- **Device coverage:** Verified via JVM checks (`checks/`), debug/release APK builds, and prior physical runs on **CPH2573** (Android 16) and **2310FPCA4I** (Android 15 — calibration 1,548 ms, 5,728 MB/s, `ShowcaseUiChecks` 13/13; see [checkpoint.md](checkpoint.md) for exact historical scope). Full multi-device E4B/GPU generation, Gemini Nano offline-manifest behavior, and sustained stress tests remain ongoing acceptance gates.
- **Safety boundaries:** `GovernanceExample` rules are literal demo rules (`sam@example.test`, `demo-password-123`, `demo-private-answer`), device-signed policies are demonstration keys rather than enterprise authority, and `checkpoint` notes apply strictly to recorded builds.

---

## Documentation, governance & licensing

| Area | Document |
| :--- | :--- |
| **Architecture & components** | [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) · [docs/ROADMAP.md](docs/ROADMAP.md) · [checkpoint.md](checkpoint.md) |
| **Security boundaries & reporting** | [SECURITY.md](SECURITY.md) · [docs/SECURITY.md](docs/SECURITY.md) |
| **Contributing & conduct** | [CONTRIBUTING.md](CONTRIBUTING.md) · [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) |
| **Licensing & third-party notices** | [LICENSING.md](LICENSING.md) · [ADDITIONAL_PERMISSIONS.md](ADDITIONAL_PERMISSIONS.md) · [THIRD_PARTY.md](THIRD_PARTY.md) · [third-party/README.md](third-party/README.md) · [docs/licenses/device-runtimes.md](docs/licenses/device-runtimes.md) |

First-party sample code (`0.7.0`, copyright **AI Arsenal Private Limited**) is licensed under [PolyForm Small Business 1.0.0](LICENSE) with [additional personal and independent developer permissions](ADDITIONAL_PERMISSIONS.md). Review [docs/licenses/device-runtimes.md](docs/licenses/device-runtimes.md) before redistributing APKs containing `litertlm-android` or optional ML Kit dependencies (`release-policy.json` restricts this repository to source-only distribution without APK/binary clearance).
