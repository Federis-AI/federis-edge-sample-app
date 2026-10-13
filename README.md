# Federis Edge Android Showcase

Native app showing real governance around host-loaded local models. The Models screen opens first. No model weights, provider keys or scripted model are bundled. A fresh app denies inference until an actual model is loaded. Test-only deterministic adapters live in the JVM checks module.

## Load Gemma 4

Obtain the exact independently licensed instruction-tuned E2B/E4B **LiteRT-LM `.litertlm`** artifact from its model publisher. GGUF, safetensors and older MediaPipe `.task` files are incompatible. Do not distribute weights with this app without a separate exact-model review.

1. Open Models; select Gemma 4 E2B or E4B and CPU or GPU.
2. Import the matching local file. Android copies it into private no-backup storage, displaying size and SHA-256. This label is user-asserted; the hash detects changes, not origin.
3. Tap Load. The app verifies the stored fingerprint and initializes LiteRT-LM on a background thread. Unsupported files/backends and insufficient storage/memory fail; there is no automatic backend/model fallback.
4. Open Try SDK, enter a request and Run through Federis Edge. Only approved buffered text is delivered, after output guards and terminal audit.
5. Unload releases runtime resources; Delete removes the imported file. Models are not automatically loaded after restart.

Allow several gigabytes of storage and device-specific native memory headroom. E4B is heavier than E2B. Model import is bounded to 8 GiB and does not allocate the entire file in the Java heap. CPU uses four threads; context is capped at 4096 tokens, generated output at 256 tokens and 16 KiB, inference deadline at 120 seconds. Battery preflight requires at least 10%. Native deadlines/cleanup remain cooperative.

## Optional ML Kit

The `offline` flavor excludes Google ML Kit and has no Internet permission. The optional `mlkit` flavor includes Prompt API under a user-approved sample-only license exception. SDK core/platform remain independent of Google model runtimes.

On Models, explicitly enable/check ML Kit to create its client. AICore reports available, downloadable, downloading or unavailable. Download is a separate confirmed provisioning action; inference never downloads a model implicitly. Tap Use available Gemini Nano only after it reports ready. No fallback occurs if AICore is unsupported. Local prompt/output processing does not mean Google services have no configuration/metrics traffic; see the screen disclosures and [Google terms](https://developers.google.com/ml-kit/terms).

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
./gradlew verifySample
./gradlew :app:installMlkitDebug
# Alternative with no Google client or Internet permission:
./gradlew :app:installOfflineDebug
```

Development APKs are version 0.3.0, debug signed. Model runtimes are optional and separately versioned; native redistribution review remains unresolved. Do not publish these APKs as a licensed production release.

## Workspace layout

```text
ai_code/
  federis_edge/                 SDK checkout (core/platform/cloud/litert + Swift)
  federis_edge_sample_app/      this application
    app/                       Android source, flavors and native instrumentation
    checks/                    24 JVM checks against production app controller
    docs/licenses/             sample runtime dependency inventory/exceptions
```

The packaged SDK lives in this app’s `sdk/` folder and is resolved through its local Maven repository, with dependency metadata and SHA-256 checks. No SDK source checkout is needed to build. The sample APK paths are `app/build/outputs/apk/mlkit/debug/app-mlkit-debug.apk` and `app/build/outputs/apk/offline/debug/app-offline-debug.apk`. Package identity and version remain `com.federis.edge.sample` / 0.3.0, so installing an update preserves imported models and app data. A local Git repository tracks this project; no remote is configured yet.

## Packaged SDK

`./gradlew verifySample` verifies the SDK checksum inventory, runs 24 app checks against the binary core, builds debug/native-test APKs and minified release APKs for both flavors, and runs lint. The optional LiteRT AAR carries JNI/reflection consumer rules. R8 9.5.23 is pinned as a build tool to support Kotlin 2.4 metadata. Release APKs are unsigned development validation outputs; device tests and native redistribution license review are separate.

To update the bundle from the SDK source checkout:

```sh
cd ../federis_edge
python3 scripts/package_android_sdk.py --destination ../federis_edge_sample_app/sdk
cd ../federis_edge_sample_app
./gradlew --refresh-dependencies verifySample
```

The source checkout is needed only for this explicit update step, not for ordinary app builds.
