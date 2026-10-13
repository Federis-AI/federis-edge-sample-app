# Federis Edge sample app checkpoint

## Active Work


### 2026-10-13 — Local image-generation benchmark
- Owner: Codex image adapter
- Goal: Evaluate SD 1.5 and SD-Turbo on phone and integrate relevant generated meme backgrounds through governance.
- Status: SD 1.5 pinned download started; runtime/transitive review found allowlist exceptions and ZIP attribution uncertainty. Benchmark build script prepared but native build/delivery stopped at license gate.
- Files touched: checkpoint.md, docs/adr/0002-image-generation-benchmark.md, docs/licenses/image-runtime-review.json, scripts/build_image_benchmark.py. Weights under ignored models/image/.
- Verification: Runtime d637cfb and ggml d25b121 pins inspected; MIT root terms plus transitive findings recorded. SD 1.5 revision/size/SHA from HF metadata pinned. Script --help passes; partial-weight rejection and unapproved-review gate checked. No native build or physical image benchmark performed; no app/SDK dependencies added.
- Blockers: miniz Unlicense and utf8proc Unicode data outside allowlist; bundled zip grant/attribution requires verification. SD-Turbo commercial registration/revenue eligibility unknown; no SD-Turbo weights downloaded. SD 1.5 4.3GB download runs in exec session 45724 to models/image/sd15-ema.safetensors (incomplete until size/hash verification). Network currently about 300-400KB/s. App binary image-output inspection/audit contract remains unimplemented; do not claim app image generation.

### 2026-10-13 — Diagnose meme failure on device
- Owner: Codex meme repair
- Goal: Read actual device error and repair the affected flow.
- Status: Latest automatic-loading APK installed successfully (12:34:29); revised foreground test APK also installed. Device meme test interrupted while phone displayed call screen; no successful meme confirmed.
- Files touched: MemeCreator, JVM checks, DeviceInferenceChecks, README, architecture and checkpoint.
- Verification: 31 JVM checks, both flavor debug/native-test/minified-release builds and lint passed. Main APK update returned Success. Headless E4B instrumentation killed by Android: exit-info reason OTHER KILLS BY SYSTEM, Cached(nirvana); no evidence of a model crash from these exits. Foreground activity added to device runner and built. Earlier E4B governed completion passed in 22.6 s. Original imports preserved; no model downloaded. git diff --check passed after whitespace cleanup.
- Blockers: Keep app foreground with stable USB connection to complete device inference. Foreground runner was superseded by call screen and returned Process crashed without meme output. Main automatic-loading update is installed. Device E4B first governed completion passed (22.6 s), but process exited during subsequent inference. Imported E2B is actually duplicate E4B by fingerprint; genuine E2B/E4B files found in device Downloads. Android SAF grant required for app discovery of other-app downloads. No meme device success claim yet.

## Completed Work

### 2026-10-13 — GitHub organisation delivery
- Owner: Codex GitHub delivery
- Goal: Push current sample app code to Federis-AI organisation, excluding models, local secrets and generated APKs.
- Status: Completed; current source and packaged SDK pushed to private https://github.com/Federis-AI/federis-edge-sample-app on main.
- Files touched: checkpoint.md.
- Verification: verifySample passed 39 application checks, both flavor debug/native-test/minified release builds, lint, SDK checksums and dependency gates. Tracked/new payload scan found no potential secret files or files above 50MB. Models, local credentials and APKs excluded. Code commit eb84c23 pushed successfully; origin/main tracking configured.
- Blockers: None; private repository.



### 2026-10-13 — Diagnose Hugging Face access
- Owner: Codex catalog connectivity
- Goal: Verify installed network permission and restore usable catalog access.
- Status: Completed; permission already granted. Clarified local-inference header, explicit catalog consent/permission status and disabled Search until consent. Updated app installed preserving data.
- Files touched: Sample ModelCatalogScreen, strings, ShowcaseUiChecks optional probeHub, README and checkpoint.md.
- Verification: ML Kit debug/native-test builds and lint passed. Both APK updates succeeded on Samsung SM-M366B RZGL42GA4ML. All 11 physical UI checks with probeHub=true passed; live SDK query returned litert-community/gemma-4-E2B-it-litert-lm (System.out PID 5513). MainActivity launch Status ok. Logs /tmp/federis-hub-connectivity-build.log and /tmp/federis-hub-phone-check.log.
- Blockers/assumptions: No weights download or inference test. Explicit consent retained; offline flavor still has no Internet permission; unrelated work preserved.


### 2026-10-13 — Fix Downloads model selection
- Owner: Codex Downloads picker
- Goal: Make individual downloaded model files selectable despite Android folder restrictions.
- Status: Completed direct Downloads file picker and explanatory UI; updated app installed on Samsung SM-M366B (RZGL42GA4ML), preserving data.
- Files touched: Sample MainActivity, strings, README and checkpoint.md.
- Verification: Original DocumentsUI Downloads tree picker had disabled USE THIS FOLDER. File import now targets Downloads with all MIME types and read grant; folder limitation explained. Debug/native-test builds and lint passed; both APK updates succeeded; all 11 physical showcase UI checks passed; app launch Status ok. File picker observed in Download and E2B/E4B .litertlm files confirmed present. git diff --check passed.
- Blockers/assumptions: No actual multi-gigabyte import or model inference performed; existing extension/fingerprint validation retained; unrelated work preserved.


### 2026-10-13 — Deploy sample to attached Samsung phone
- Owner: Codex sample deployment
- Goal: Build and install latest ML Kit sample while preserving device data.
- Status: Completed installation and launch on Samsung SM-M366B, USB serial RZGL42GA4ML; app 0.3.0 (3).
- Files touched: checkpoint.md; generated app build outputs.
- Verification: Normal offline Gradle ML Kit debug app/native-test build passed. Both APK updates returned Success with install -r. All 11 physical showcase UI checks passed, including device profile/catalog without network, signed policy/guardrail authoring and blocked requests. MainActivity cold launch returned Status ok and was verified foreground. Logs: /tmp/federis-mobile-deploy-build.log and /tmp/federis-mobile-ui-checks.log.
- Blockers/assumptions: No model weights downloaded, licenses accepted or real model inference tested. Startup check skipped automatic model loading; app data retained. Unrelated image/meme work preserved.


### 2026-10-13 — Device-aware Hugging Face model catalog
- Owner: Codex model catalog
- Goal: Add optional model discovery/filtering, device assessments, consented integrity-checked download and governed configuration in the sample.
- Status: Completed optional Android catalog/provisioning APIs, read-only device profiler, signed provider activation and sample catalog/configuration UI.
- Files touched: Optional Android catalog module, SDK packaging/checks/docs and sample catalog UI/runtime integration.
- Verification: SDK 107 checks, module/test builds, lint and per-module dependency gate passed. Live SDK Hub metadata check resolved E2B commit b3ca0d2f076785a8f4b2219ddbd2bdb99954eae1/nine pinned variants without weights; newest API returned 200. Sample 39 checks, both debug/native-test/minified-release APKs, lint, SDK integrity and dependency gates passed. Developer integration source compiled against binary bundle. Native catalog/profile smoke checks compiled, not device-executed. Links/foundation/implementation/network markers/whitespace passed.
- Blockers/assumptions: Publisher metadata and RAM estimates are not compatibility proof. Default bridge is text-only CPU/GPU; NPU needs host-probed runtime and exact artifact verification. No weights obtained or prompts/profile/audit uploaded. Large downloads/accelerators remain device gates. Unrelated sample work preserved; sample has no remote and mixed working changes remain local.

### 2026-10-13 — Policy and guardrail authoring
- Owner: Codex governance authoring
- Goal: Add SDK authoring APIs and an interactive sample policy/guardrail creator without unsigned activation or guard replacement.
- Status: Completed Android authoring APIs and separate Policy creator screen; refreshed binary SDK in sample.
- Files touched: SDK Authoring/FederisEdge/checks/packaging/docs and sample PolicyEditor/controller/factory/MainActivity/strings/native checks/bundled SDK.
- Verification: SDK 90 checks, module/test APK builds, lint and dependency gate passed; bundle verifies authoring API classes. Sample 36 checks, both debug/native-test/minified release APKs, lint, dependency inventory and SDK integrity gate passed against refreshed artifacts. Native creator smoke check compiled but not run on device. Documentation links, foundation, implementation/network marker scan and whitespace checks passed. No new dependencies or model/provider calls introduced.
- Blockers/assumptions: App uses explicitly labelled demo signing and session-only custom rules; production policy approval/persistence remains host-owned. Unrelated image/meme work preserved; sample has no remote and its mixed working changes are left local.

### 2026-10-13 — Install meme APK on phone
- Owner: Codex device install
- Goal: Install updated sample APK preserving app data.
- Status: Completed initial meme APK installation.
- Files touched: checkpoint.md only.
- Verification: adb install -r returned Success; package lastUpdateTime 2026-10-13 11:17:06. User ran meme flow with E4B loaded; subsequent formatting issue tracked separately.
- Blockers: None for initial installation.

### 2026-10-13 — Governed meme creator
- Owner: Codex meme feature
- Goal: Generate captions through Federis Edge and render/export a local meme image.
- Status: Completed implementation: Memes tab, bounded idea, two local illustrated templates, strict approved-caption parsing, cancellation, explicit PNG file export.
- Files touched: MainActivity, MemeCreator, MemeRenderer, strings, JVM/native checks, README, architecture and checkpoint.
- Verification: Final verifySample passed all 29 JVM checks, SDK integrity/dependency gates, both flavor debug/native-test/minified-release APK builds and lint (zero errors; toolchain warnings remain). git diff --check passed. Five new JVM checks cover success, input/output denial, terminal audit failure and malformed/oversized input. Native screen/PNG smoke test compiled, not executed.
- Blockers/assumptions: adb reports no connected device. Real-model caption quality, native preview and file export remain device acceptance gates. AI writes text captions; Android draws templates. No new dependencies, model downloads or image-generation/cloud service. Existing runtime license uncertainty remains.


### 2026-10-13 — App explanation
- Owner: Codex app walkthrough
- Goal: Explain current app behavior and architecture from source.
- Status: Completed documentation and source walkthrough.
- Files touched: checkpoint.md only.
- Verification: Read README, architecture/security/roadmap, native screen code, production controller, Android factory, runtime registry and manifest. No builds or device tests run; existing verification is identified as recorded evidence.
- Blockers: None. Documentation has older SDK-wide roadmap/security evidence; app README carries newer app-specific device boundaries.


### 2026-10-13 — Packaged SDK app integration
- Owner: Codex SDK packaging
- Goal: Build versioned SDK artifacts with dependency metadata and integrate them into the sample without a source checkout dependency.
- Status: Completed local SDK bundle and artifact-only integration into the sample.
- Files touched: SDK publication/build/scripts/docs and sample settings/build/sdk bundle.
- Verification: SDK bundle validates four API-bearing JAR/AAR modules, POM/GMM dependencies, sources and consumer rules; SDK 80 checks passed. Sample 24 checks, both debug/native-test/minified release APKs and lint passed against Maven binaries. Standalone temporary app (no SDK checkout) passed 24 checks and rebuilt offline APK. Tampered SDK JAR rejected by app integrity gate. Shrunk APKs retained JNI identifiers/arm64 library; R8 9.5.23 fixes Kotlin metadata compatibility. No device inference rerun.
- Blockers/assumptions: Local development bundle only; no external registry publishing or production/license-clearance claim.


### 2026-10-13 — Independent sample application workspace
- Owner: Codex repository separation
- Goal: Move Android application out of SDK-only repository into sibling project.
- Status: Completed; independent app/checks Gradle build consumes sibling SDK through includeBuild. No remote configured.
- Files touched: app/, checks/, Gradle wrapper/settings/build, README, instructions and docs.
- Verification: verifySample passed: 24 app/controller checks, offline/ML Kit debug and native instrumentation APK builds, clean lint and pinned dependency gate. SDK standalone verifySdk passed 80 checks without sample sources. Application package/version retained; no models, credentials or APKs are tracked. No new device test run.
- Blockers/assumptions: Default SDK checkout ../federis_edge/packages/android, override federisSdkDir supported. License exceptions and physical-model verification limits preserved in docs.
