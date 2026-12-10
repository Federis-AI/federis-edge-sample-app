# Device runtime dependency review — 2026-10-12

Core/platform/cloud do not depend on model execution packages. Models are never downloaded by builds or bundled in APKs.

## LiteRT-LM 0.18.0 — development exception; redistribution review unresolved

Pinned candidate: `com.google.ai.edge.litertlm:litertlm-android:0.18.0`.
Official POM declares Apache-2.0. The actual AAR contains `LICENSE` and `THIRD_PARTY_NOTICE.txt`.
The notice includes Eigen MPL-2.0 text (around line 5410), a Google Runtime Environment section containing GPL-2.0 (around line 6910), and further toolchain notices/exceptions. A notice collection does not prove which listed sources are linked, but the native binary composition has not been established. Do not claim the native package is cleared under the repository Apache/MIT/BSD-only rule. The user explicitly requested completion with LiteRT and installation on their phone on 2026-10-12 after disclosure. This authorizes a development sample build and device installation, not public package distribution or production license clearance. Do not publicly distribute or publish the runtime AAR/APK until a component-level native review resolves this.

Candidate AAR SHA-256: `706cbb8a87739b2818111bf3a19a78b8f7781586d10f80adf3415581fab7595f`.
Source: https://github.com/google-ai-edge/LiteRT-LM/tree/v0.18.0
Artifact/POM: https://dl.google.com/dl/android/maven2/com/google/ai/edge/litertlm/litertlm-android/0.18.0/

## ML Kit — user-authorized optional sample exception

User explicitly approved optional ML Kit in the sample on 2026-10-12 after disclosure of separate terms and usage metrics. This does not change core licensing rules. `com.google.mlkit:genai-prompt:1.0.0-beta4` has ML Kit Terms of Service, not an Apache/MIT/BSD license. Google Play services dependencies also use Google terms. They are reached only through the optional SDK adapter `com.federis.edge:mlkit` (held out of the default community SDK build, `-PfederisGeminiNano=true`) and enter the sample only with `-PenableGeminiNano=true`; default builds exclude them. Internet permission is the independent `online` flavor.

- https://developers.google.com/ml-kit/terms
- https://developers.google.com/ml-kit/genai-terms
- https://developers.google.com/ml-kit/genai/prompt/android/get-started

No claim is made that opting in disables Google metrics/configuration traffic. The inference route is local; AICore/Google services remain outside the SDK transport control boundary. No client is constructed before explicit enablement. Provisioning requires a separate user action.

## Exact model targets

Reviewed model cards describe Apache-2.0 Gemma 4 E2B/E4B instruction-tuned LiteRT-LM packages:
- https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm
- https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm

These are distinct from earlier Gemma versions and other formats. No weights were obtained or redistributed. The sample records SHA-256 of a host-selected file for integrity on subsequent loads; the user-selected E2B/E4B label is an assertion, not provenance verification. Production hosts must pin reviewed artifact hashes/version and verification keys. Include exact notices/terms when independently distributing models.

## Resolved sample inventory

`sample-runtime-coordinates.txt` pins the actual resolved sample dependency graph. Its extra Google terms and non-permissive notices are confined to the explicit development sample exceptions. AndroidX, Kotlin/coroutines, Gson, Guava and Google data transport are permissive components; reactive-streams uses CC0 and checker annotations have MIT/GPL-with-classpath licensing alternatives; these sample transitive dependencies are not added to core. No component-level native clearance is claimed. The core/platform/cloud graph still uses an independent strict allowlist. Builds reject new sample coordinates not in the inventory.

ML Kit automatic `MlKitInitProvider` and unused AndroidX startup initialization are removed from the merged sample manifest. Manual public `MlKit.initialize(context)` is called only from explicit enablement, following https://developers.google.com/android/reference/com/google/mlkit/common/MlKit . Once enabled, Google services may send metrics/configuration traffic; disabling app UI does not revoke already-started system-service jobs.

Packaged SDK coordinates are local, thin JAR/AAR modules with transitive Maven dependencies; upstream runtime binaries are not embedded in the SDK folder. R8 9.5.23 is a build-only compatible shrinker (BSD/Apache per Google Maven POM), not an added runtime dependency.
