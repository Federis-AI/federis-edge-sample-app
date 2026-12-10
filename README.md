# Federis Edge Android Showcase

Native app showing real governance around host-loaded local models. The Models screen opens first. No model weights, provider keys or scripted model are bundled. A fresh app denies inference until an actual model is loaded. Test-only deterministic adapters live in the JVM checks module.

## Load a local model

Obtain an independently licensed **LiteRT-LM `.litertlm`** text model from its publisher, or download one in the online build through **Find models on Hugging Face**. GGUF, safetensors and older MediaPipe `.task` files are incompatible. Do not distribute weights with this app without a separate exact-model review.

1. Open Models; choose CPU or GPU.
2. Import any `.litertlm` file into the single imported-model slot (route `local`); a new import replaces the previous one. Android copies it into private no-backup storage, displaying size and SHA-256. The filename is not trusted as an identity; the hash detects changes, not origin.
3. Tap Load. The app verifies the stored fingerprint and initializes LiteRT-LM on a background thread. Unsupported files/backends and insufficient storage/memory fail; there is no automatic backend/model fallback.
4. Open Try SDK, enter a request and Run through Federis Edge. Only approved buffered text is delivered, after output guards and terminal audit.
5. Unload releases runtime resources; Delete removes the imported file. Startup tries the imported model on CPU with a conservative memory reserve, then an already available Gemini Nano model in a `-PenableGeminiNano=true` build. Native allocation failure can still occur despite the memory estimate. No model is downloaded automatically.

Allow several gigabytes of storage and device-specific native memory headroom. Model import is bounded to 8 GiB and does not allocate the entire file in the Java heap. CPU uses four threads; context is capped at 4096 tokens, generated output at 256 tokens and 16 KiB, inference deadline at 120 seconds. Battery preflight requires at least 10%. Native deadlines/cleanup remain cooperative.

## Everyday AI tools

Open **Tools** for six local text use cases:

| Tool | Example | Options |
| --- | --- | --- |
| Reply helper | Apologise for arriving late | Friendly, formal or brief |
| Improve my writing | Polish a rough message | Clear, friendly or formal |
| Summarise text | Extract points from a short note | Main points, action items or plain language |
| Translate | Translate a travel phrase | Hindi, English, Tamil, Telugu, Marathi or Bengali |
| Meal ideas | Use ingredients already at home | Quick, vegetarian or budget friendly |
| Plan my day | Fit errands into available time | Priorities, time blocks or small first steps |

Choose a tool and option, use **Try an example** or enter your own text, select public/internal classification, and tap **Create my draft**. A loaded model is required. Review approved results and explicitly copy them if useful. This does not send messages, fetch current facts, book anything, or schedule reminders. Translation quality/language coverage depends on the selected model.

Input is limited to 1,600 UTF-8 bytes, with a separate 2,048-byte bound on the full prompt. Requests use the existing assistant purpose, selected local route and mandatory guards/audit. Runtime or authored policy may impose narrower limits. Switching tools/options or beginning a new request clears the previous result; editing input hides the stale preview. Draft inputs/results remain in activity memory, are not saved by this screen, and are excluded from default audit content. Explicit copy places a draft on the system clipboard. No dependencies, providers, network services or model weights are added.

## Test policy and guardrail examples

Open **Try policy and guardrail examples** from **Tools** or **Policy**. The gallery includes:

| Example | What to test |
| --- | --- |
| Block a demo secret | `demo-password-123` is denied before model execution |
| Hide a demo email | Exact `sam@example.test` is replaced with `[email hidden]` |
| Block a phrase in output | Candidate text containing `demo-private-answer` is blocked |
| Public data only | Requests classified internal are denied |
| Assistant purpose only | Support-purpose requests are denied |
| Short requests only | An 80-byte request exceeds a 64-byte policy limit |
| Keep inference local | An explicit cloud request is denied |

**Preview sample guard** runs the individual rule without inference. **Activate this signed demo example** adds the selected restriction to the current device-signed policy, retaining existing guards and narrower restrictions. **Test preflight** runs actual SDK evaluation and reports model-call count; it needs no loaded model and is advisory. **Run sample** uses the loaded model and repeats all checks, output inspection and audit. Only approved output is delivered.

Rules/restrictions accumulate for the current demo session and can affect other tools. Restart the app for a fresh demonstration policy; this is not a production policy reset mechanism. Existing signed expiry is retained when activating an example; an expired policy cannot be refreshed this way. Other active restrictions can also deny a sample. Output blocking with a real model is conditional on whether it emits the specified phrase; the deterministic candidate-output preview is not an execution token or proof of broad moderation. Literal redaction/blocking covers only these synthetic samples, not general PII/secret/safety detection.

## Optional Gemini Nano (ML Kit) and network

Two independent build switches:

- **Gemini Nano** uses the optional SDK adapter `com.federis.edge:mlkit` (`GeminiNanoAdapter`, `GeminiNanoRuntime : ManagedLocalRuntime`), held out of the default community SDK build. It is excluded by default; opt in with `-PenableGeminiNano=true` (build the SDK bundle with `-PfederisGeminiNano=true` too). Without the switch the APK contains no ML Kit code and Nano shows as not included. Google ML Kit terms apply under the user-approved sample-only exception. The adapter adds no Internet permission.
- **Network** is the `network` flavor: `offline` (default) declares no Internet permission; `online` adds it for the Hugging Face catalog/downloads after in-app opt-in. Local inference never needs network.

When local startup loading cannot succeed, a Gemini Nano build automatically creates a client and checks availability, as configured for this sample. You can also check manually on Models. AICore reports available, downloadable, downloading or unavailable. Download is a separate confirmed provisioning action; inference never downloads a model implicitly. Tap Use available Gemini Nano only after it reports ready. No fallback occurs if AICore is unsupported. Local prompt/output processing does not mean Google services have no configuration/metrics traffic; see the screen disclosures and [Google terms](https://developers.google.com/ml-kit/terms).

Gemini Nano is a system-managed model-family alias, not a pinned weight revision. This sample does not prove the exact AICore model's provenance or block system-service traffic. Production apps must account for those trust and network boundaries.

## SDK demonstrations

Policy, guard, audit and route checks remain executable. Input block, purpose/classification denial, cloud-offline denial, guard failure and preflight audit failure prevent model execution. Terminal audit failure suppresses generated output. Policies are device-signed demo policies, not a production authority.

Real models are nondeterministic: the output-block example asks for the restricted literal, and denies only if the model actually emits it. The deadline example uses real latency rather than an injected delay. The cancellation example requests cancellation after 250 ms. Redaction still re-evaluates transformed input before inference. The audit viewer requires explicit export consent and contains metadata only.

## Validation boundary

On CPH2573 Android 16, the final APK installed, nine native UI checks passed, E2B loaded on CPU with a publisher-matching fingerprint, and AICore reported Prompt API unavailable. Full model generation and E4B/GPU tests remain unverified after device disconnection. JVM test adapters validate routing, guards, audit failures and lifecycle seams; they do not establish Gemma/AICore compatibility. Physical acceptance must load both target files, exercise CPU/GPU where supported, check unsupported and downloadable AICore states, test cancellation/background teardown, and inspect output guard/audit denial on a device.

See [runtime license review](docs/licenses/device-runtimes.md) before building or redistributing a runtime APK. LiteRT native package clearance is unresolved.

## Build and install

Use JDK 17, Kotlin 2.4.0 (pinned), Android SDK 36 and the checked-in wrapper.

```sh
./gradlew verifySample                                   # Nano excluded
./gradlew -PenableGeminiNano=true verifySample           # Nano included
./gradlew :app:installOfflineDebug                       # no Internet permission, no ML Kit
./gradlew :app:installOnlineDebug                        # Internet for Hugging Face, no ML Kit
./gradlew -PenableGeminiNano=true :app:installOnlineDebug # Internet + Gemini Nano
```

Development APKs are version 0.3.0, debug signed. Model runtimes are optional and separately versioned; native redistribution review remains unresolved. Do not publish these APKs as a licensed production release.

## Workspace layout

```text
federis-edge-community/         public community SDK source (Android packages/android + Swift)
federis-edge-sample-app/        this application
  app/                         Android source, flavors, native instrumentation and LiteRtRuntime adapter
  checks/                      31 JVM checks against production app controller
  docs/licenses/               sample runtime dependency inventory/exceptions
```

The app consumes the external Federis Edge Community SDK `0.1.0-preview.5` (`core`, `platform`, `catalog`, `rag`, `vector`) from a Maven repository outside this checkout; no SDK binaries are vendored. The sample APK paths are `app/build/outputs/apk/mlkit/debug/app-mlkit-debug.apk` and `app/build/outputs/apk/offline/debug/app-offline-debug.apk`. Package identity and version remain `com.federis.edge.sample` / 0.3.0, so installing an update preserves imported models and app data.

## Community SDK and local runtime

Build the SDK bundle, then point the app at it:

```sh
cd ../federis-edge-community/packages/android
./gradlew -PfederisDeveloperPreview=true bundleSdk
export FEDERIS_SDK_MAVEN_REPO="$PWD/build/developer-preview-5/sdk-bundle/maven"
cd ../../../federis-edge-sample-app
./gradlew verifySample
```

`-PfederisSdkMavenRepo=<path>` works instead of the environment variable. `./gradlew verifySample` checks that the app resolves exactly the preview.5 binary modules, runs 31 app checks, builds debug/native-test APKs and minified release APKs for both flavors, and runs lint. R8 9.5.23 is pinned as a build tool to support Kotlin 2.4 metadata. Release APKs are unsigned development validation outputs; device tests and native redistribution license review are separate.

The community SDK bundles no inference engine. LiteRT-LM is connected in app code through the SDK runtime contracts:

- `app/src/main/kotlin/com/federis/edge/LiteRtRuntime.kt` implements `LoadedDeviceRuntime` (a `ManagedLocalRuntime`, i.e. the SDK `LocalRuntime` plus `close()`) over `com.google.ai.edge.litertlm:litertlm-android:0.18.0`. It honours SDK cancellation and the signed byte/token limits, and writes output only to the SDK `OutputSink`.
- Imported `.litertlm` file: `LiteRtRuntime.load(...)` is activated in `DeviceRuntimeRegistry`, whose `HostLocalProvider` per model is the only path the SDK uses to reach the engine.
- Hugging Face catalog models: `LiteRtRuntime.loader(cacheDir)` is the `LocalModelLoader` passed to `ModelProvisioner.configureModel`, which checks device fit and the exact hash before loading.
- `app/proguard-rules.pro` keeps `com.google.ai.edge.litertlm.**` for JNI/reflection in minified builds (previously a consumer rule of the private `litert` AAR).

### Automatic model discovery

Use **Select model folder for automatic discovery** once to grant read access to a model directory. Android restricts the Downloads root; select a subfolder containing the models, or import each existing Downloads file individually. The app persists the read grant and imports a `.litertlm` file only when the folder holds exactly one (with several, choose one with **Select model from Downloads or other files**); filenames are not provenance. Files are copied to private storage with bounds and fingerprints before use. Startup loads the imported model, requiring available memory of at least 1.5 times model size plus 1.5 GiB reserve and no low-memory flag. It then checks available ML Kit only in that build; no implicit provisioning or cloud inference. This automatic route choice is explicitly authorized for the sample, and every request still passes the governed pipeline.

## Image-generation evaluation (pending)

SD 1.5 / SD-Turbo evaluation is tracked in `docs/adr/0002-image-generation-benchmark.md`. The current app still renders fixed drawn backgrounds: no image model is integrated. A pinned external Android benchmark build script exists at `scripts/build_image_benchmark.py`, but its exact transitive license review remains unapproved (`docs/licenses/image-runtime-review.json`). SD 1.5 weights are being provisioned separately in ignored local storage and must pass complete-file size/SHA checks before any use. SD-Turbo is deferred pending commercial-license eligibility. No image benchmark or phone compatibility result is available yet.

## Create policies and guardrails

Open Policy → Create policies and guardrails. Set permissions, local routes, lifetime and budgets; create block/redaction rules for input/output/both; preview without calling a model; add to the draft, review, then sign and activate. Existing mandatory guards stay enforced, cloud stays disabled, and SDK config ceilings cannot be widened. New immutable rule IDs bind their contents to the signed policy. The device key is demo-only. Custom active policies/rules last for this session; restarting/recreating restores defaults. Nothing is automatically uploaded or persisted. See the SDK’s docs/POLICY_GUARDRAIL_AUTHORING.md for production authority/provisioning methods.

## Device-aware Hugging Face catalog

Models → Find models on Hugging Face opens hardware/RAM inspection, explicit Hub opt-in, device-candidate or broader Hub search, pagination, modalities/capabilities/sort, CPU/GPU/NPU selection and pinned artifact details. Review the publisher/base-model license for the exact revision/file before Download. Configure rechecks memory/integrity, loads the selected LiteRT file and activates a signed model-specific route, preserving guards, permissions, limits and expiry. A forbidden catalog route is not silently restored. No inference bypass or fallback is added.

The offline flavor cannot contact the Hub; the online flavor has Internet permission. Default runtime support is text-only CPU/GPU. NPU/chip-specific and other formats remain unsupported unless a separately reviewed host runtime verifies them. Memory fit is an estimate and GPU drivers still require testing. Gated models need host-resolved credentials; this sample embeds none. Downloaded files are cached, but custom model activation and list UI are session-owned; after restart, rediscover the pinned artifact to reuse a verified cache or use an explicit protected host configuration workflow. SDK docs/MODEL_CATALOG.md documents the public APIs.

### Selecting models from Downloads

In Models, choose the matching Gemma model, then **Select model from Downloads or other files**, review the notice and tap **Select file**. Choose the `.litertlm` file itself. Android restricts whole-folder access to Downloads, so its **Use this folder** button is disabled. Automatic discovery requires a separate folder you create for models; individual file import works directly from Downloads. The file picker shows all file types, while import validates the `.litertlm` extension and fingerprints the copied file.

### Hugging Face network access

The online flavor has Android Internet permission; local inference does not require network access. In **Models → Find models on Hugging Face**, tick **Allow contact with Hugging Face for catalog and downloads**, then tap **Search Hub**. Permission status is shown on this screen; Search is disabled until consent is selected. The offline variant intentionally cannot contact the Hub. Downloads require a separate review of the exact model license and artifact.

### Local RAG SDK integration

The app resolves the optional community SDK module `com.federis.edge:rag:0.1.0-preview.5`. See the federis-edge-community documentation for governed document indexing, local embedding adapters and SLM retrieval-augmented answers. A host must supply actual licensed local embedding inference and authorized document text. This sample has no RAG screen or embedding weights configured; existing Gemma text-generation routes alone do not provide embedding vectors.

### Manage local vector storage

Open **Models → Manage local vector database**. Explicitly install/open the app-private encrypted SQLite database, create an empty collection with the exact embedding provider/model IDs and dimensions, inspect counts, check integrity, compact or close it. Closing keeps data. Collection deletion and database/key uninstall require confirmation. This screen performs no inference or embedding-model download; use actual governed embedding/SLM adapters and authorized documents through the SDK for RAG. Its app-owned demonstration management authorizer must be replaced with authenticated ownership/admin rules in production. No RAG document-qa screen is claimed. See the federis-edge-community vector module documentation.
