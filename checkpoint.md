# Federis Edge sample app checkpoint

## Active Work


### 2026-10-13 — Install everyday tools and example APK
- Owner: Codex tools deployment
- Goal: Update attached phone with latest everyday tools and governance example gallery, preserving app data.
- Status: Waiting for device connection; no installation attempted.
- Files touched: checkpoint.md only.
- Verification: macOS USB detects Samsung RZGL42GA4ML. adb still lists no devices after restarting its server. Both debug APKs exist.
- Blockers: Physical Samsung USB connection exists, but USB debugging is unavailable. Enable debugging and authorize this computer; then inspect installed variant and update with -r --no-streaming.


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

### 2026-12-16 — Update sample to 0.7.0, target SDK 0.1.0, and refresh governance/documentation on main
- Goal: Align `main` with published community SDK `0.1.0` (`d6886ffafc9206df6bd9b8b801b322db3a0c0ad4`), bump sample version to `0.7.0` (`versionCode = 4`), add `CODE_OF_CONDUCT.md`, `CONTRIBUTING.md`, and root `SECURITY.md`, and update `README.md`, `LICENSING.md`, `THIRD_PARTY.md`, `third-party/README.md`, `docs/ARCHITECTURE.md`, `docs/SECURITY.md`, and `docs/ROADMAP.md`.
- Status: Completed and verified on `main`.
- Files touched: `app/build.gradle.kts`, `checks/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `docs/licenses/sample-runtime-coordinates.txt`, `release-policy.json`, `README.md`, `CODE_OF_CONDUCT.md`, `CONTRIBUTING.md`, `SECURITY.md`, `LICENSING.md`, `THIRD_PARTY.md`, `third-party/README.md`, `docs/ARCHITECTURE.md`, `docs/SECURITY.md`, `docs/ROADMAP.md`, `checkpoint.md`.
- Verification: `./gradlew verifySample --console=plain` against external SDK `0.1.0` bundle PASSED (`verifyCommunitySdk`, `verifySampleRuntimeDependencies`, `40` checks in `:checks:run`, offline/online debug/androidTest/minified release builds, and lint; `BUILD SUCCESSFUL in 1m 29s`). Note: `-PenableGeminiNano=true` remains opt-in and requires optional `:mlkit` module from `feat/mlkit-gemini-nano-adapter`.


### 2026-12-10 — Consume community SDK 0.1.0-preview.5 with app-owned LiteRT LocalRuntime
- Owner: Claude Code (branch feat/community-sdk-local-runtime, worktree federis-edge-sample-app-community-runtime; uncommitted per user instruction)
- Goal: Replace bundled private SDK 0.1.0-dev (incl. com.federis.edge:litert) with external federis-edge-community 0.1.0-preview.5; configure LiteRT through SDK LocalRuntime/ManagedLocalRuntime/LocalModelLoader in app code.
- Status: Completed, not committed.
- Files touched: settings.gradle.kts (external SDK repo via FEDERIS_SDK_MAVEN_REPO / -PfederisSdkMavenRepo), build.gradle.kts (verifyBundledSdk replaced by verifyCommunitySdk), app/build.gradle.kts (preview.5 deps, litertlm-android:0.18.0 direct, proguard-rules.pro), app/proguard-rules.pro (new), checks/build.gradle.kts, app/src/main/kotlin/com/federis/edge/LiteRtRuntime.kt (renamed from LiteRtLoadedRuntime.kt; LiteRtRuntime implements LoadedDeviceRuntime, plus LocalModelLoader factory), MainActivity.kt (3 load sites), androidTest DeviceInferenceChecks.kt, docs/licenses/sample-runtime-coordinates.txt (regenerated: only com.federis.edge coordinates changed), README.md, docs/ARCHITECTURE.md, sdk/ (removed).
- Verification: community SDK bundleSdk BUILD SUCCESSFUL (203 SDK governance checks). Sample verifySample BUILD SUCCESSFUL: verifyCommunitySdk PASS, verifySampleRuntimeDependencies PASS, 47 sample application checks PASS, debug + native-test APKs and minified release APKs for mlkit/offline, lint. Minified offline release APK retains com.google.ai.edge.litertlm classes and lib/arm64-v8a/liblitertlm_jni.so.
- Blockers/assumptions: No new third-party dependency (litertlm-android:0.18.0 already in approved inventory). Physical-device LiteRT inference not re-run on this branch. Stale 2026-10-13 Active entries untouched.
- Follow-up (same day): Gemini Nano moved to held-out SDK adapter com.federis.edge:mlkit (federis-edge-community branch feat/mlkit-gemini-nano-adapter, -PfederisGeminiNano=true); sample opt-in -PenableGeminiNano=true (default excluded); flavors replaced by independent `network` dimension offline (default, INTERNET removed even when ML Kit merges it via datatransport transport-backend-cct) / online. Debug applicationIdSuffix .communityruntime for side-by-side install. Verification: verifySample PASS with Nano off and on (47 checks each); merged manifests: offline 0 INTERNET, online 1, aicore BIND_SERVICE only with Nano; Nano-off APKs contain no com.google.mlkit classes. Gemini Nano on device with INTERNET removed is UNVERIFIED.
- Follow-up (same day): device-fit model recommender. SDK (local worktree /Users/ashok/Desktop/federis-edge-community-recommender, branch feat/model-recommender, not pushed): catalog ModelRecommender/RecommendationTier/DevicePerformanceProfile/MeasuredThroughput/RecommendationThresholds (smooth = 15 tok/s, user decision), platform AndroidPerformanceCalibrator (bounded parallel arraycopy bandwidth test, ~1.5 s). Sample: DevicePerformance store (fingerprint-keyed, last 5 runs, median), LiteRtRuntime.lastDecode from LiteRT BenchmarkInfo recorded on every governed catalog run, catalog screen calibration section + tier badges + rank-by-fit, DevicePerformanceChecks instrumentation. Verification: SDK bundleSdk PASS (212 governance checks incl. 9 recommender, API baseline additive); sample verifySample PASS (47) against recommender bundle. Device run of DevicePerformanceChecks/ShowcaseUiChecks pending (phone disconnected). Hide-Nano-card change: ShowcaseUiChecks 14/14 on device. Device runs on 2310FPCA4I (Android 15): DevicePerformanceChecks 3/3 (calibration 1548 ms, 5728 MB/s), ShowcaseUiChecks 14/14.
- Follow-up (same day): removed fixed Gemma 4 E2B/E4B slots (user decision: one generic import). DeviceModel = IMPORTED (route local, provider local-file) / NANO / CATALOG; any .litertlm imports into one slot; folder discovery imports only when exactly one .litertlm present; route gemma-e4b gone. Files: DeviceModels.kt, AutoModelSelection.kt, ModelFiles.kt, MainActivity.kt, strings.xml, DeviceInferenceChecks.kt, checks Checks.kt, README.md. verifySample PASS (46 checks; per-route check now 3 routes). Device 2310FPCA4I: ShowcaseUiChecks 14/14.
- Follow-up (same day): Models empty state: Delete imported file / Unload active model disabled unless a file is imported / a model is active (UI check added). Catalog: optional user-entered Hugging Face token (HubTokenStore, Android Keystore AES-GCM, passed as HubCredentials to HuggingFaceCatalog and ModelProvisioner; never bundled or logged; a token pasted in chat was NOT used and should be revoked). Search mode All models / Models that fit this device; pagination follows Hub Link cursors until 10 more results, end of results, or Load all remaining (cap 1000 loaded). Live Hub: search=gemma + litert-lm filter = 239 repos / 5 pages. verifySample PASS (46); device ShowcaseUiChecks 14/14.
- Follow-up (2026-12-10): Memes tab and feature removed (MemeCreator, MemeRenderer, meme strings, 6 JVM meme checks, README/ARCHITECTURE sections; device inference check now verifies an approved completion). Tabs: Try SDK, Policy, Audit, Integration, Models, Tools. Models tab simplified into Active model (status, GPU, Load/Unload, Delete), Add a model (Hugging Face, import file, models folder) and vector database cards. Hugging Face screen redesigned: auto device profile on open, compact device + speed card, access card (consent + token), search card with Show mode and folded filters, one card per result with tier pill and inline files, Load more / Load all row. Gated files downloadable only with a saved token. Shared style in new Ui.kt. verifySample PASS (40). Online debug + test APKs built; installed on 2310FPCA4I after approval; ShowcaseUiChecks 13/13. Pending (not installed): tab strip fills screen width (fillViewport + weighted tabs); user will request reinstall together with further changes. Further (2026-12-10): catalog search has no fixed default keyword (blank = all); results show 10 per press with Load 10 more (buffered pages, fetch only when needed); Load all removed; all Spinners use MODE_DIALOG so scrolling cannot drag-open a dropdown; root padding includes IME insets + SOFT_INPUT_ADJUST_RESIZE (keyboard-safe); active tab highlighted (sub-screens map to parent tab). verifySample PASS (40). APKs built; installed on 2310FPCA4I after approval, ShowcaseUiChecks 13/13. Pending (code only, not built/installed per user): Show dropdown replaced by segmented row "Device fit" | "All" (light row background, selected highlighted) via Ui.segmented. Catalog fetch now stages Hub pages and publishes each 10-result batch at once (no one-by-one appearance; cancel keeps fetched batch). sdk/ vendored Maven folder already deleted from this worktree (uncommitted deletion; build uses external FEDERIS_SDK_MAVEN_REPO, as on codex/public-community-20261210).

### 2026-10-13 — Publish both current codebases
- Owner: Codex GitHub delivery
- Goal: Commit and push the current SDK and sample app codebases to their Federis-AI repositories.
- Status: Both current codebases published to existing private Federis-AI repositories; recording delivery verification.
- Files touched: checkpoint.md; current sample app source, docs and validated SDK bundle.
- Verification: Sample code commit 6892b9a pushed and remote main SHA matched. SDK implementation 78ecf8f already matched remote main. Sample staged publication scan and whitespace passed; bundled SDK checksum/binary dependency check passed. Latest full SDK/sample builds and physical tests recorded in prior completed entries.
- Blockers/assumptions: None for GitHub delivery. Ignored model weights, local credentials and generated builds excluded; existing repository privacy and other active entries preserved.


### 2026-10-13 — Managed local vector database sample integration
- Owner: Codex vector storage
- Goal: Refresh optional vector SDK artifact and provide an explicit offline database management screen.
- Status: Completed binary SDK integration and explicit vector database management UI; final corrected ML Kit debug APK installed preserving data.
- Files touched: SDK bundle, VectorDatabaseScreen, minimal MainActivity/strings integration, build/dependency gates and README.
- Verification: 149 SDK checks; 47 sample checks plus full verifySample build/lint/integrity gates; 15 native database and 14 UI checks passed on Samsung SM-M366B RZGL42GA4ML. Native UI test confirms management opens without automatic database/model creation. Final APK installed with -r --no-streaming.
- Blockers/assumptions: Host provides real local embedding/SLM runtime and authorized documents; real-model end-to-end RAG and iOS persistent vector parity remain unverified. No new third-party dependency or bundled weights. Other active work preserved.


### 2026-10-13 — Integrate optional RAG SDK bundle
- Owner: Codex RAG SDK
- Goal: Add bounded local document ingestion, host embedding adapter, retrieval and governed SLM answers with sources.
- Status: Completed optional Android rag module, LocalEmbeddingProvider and LocalRag APIs; documented ADR/integration example; bundled and integrated binary dependency in sample.
- Files touched: rag module, checks, Gradle packaging/dependency gates, package script, SDK docs/examples; sample sdk/, dependency gates/inventory and README.
- Verification: 131 Android/JVM checks passed (24 RAG checks); full SDK native/test builds, lint and dependency gate passed. Developer integration example compiled. SDK archive and API/metadata/SHA manifest validated (502140 bytes); bundled RAG guide/example/ADR present and final SHA gate passed; sample 47 checks plus both debug/native-test/minified-release variants, lint, binary integrity/dependency gates passed. Foundation, implementation scan, RAG doc links and whitespace passed. Logs /tmp/federis-rag-final-checks.log, /tmp/federis-rag-verify.log, /tmp/federis-rag-doccheck.log, /tmp/federis-rag-package.log and /tmp/federis-rag-sample-verify.log.
- Blockers/assumptions: Host supplies real offline embedding/SLM models, tokenizer/runtime, authorized document text and access decisions. No new external dependency, weights or server. Text-only session index; no persistent index, RAG sample UI, Swift parity or physical real-model RAG evidence. Other sample work preserved.


### 2026-10-13 — Testable governance examples
- Owner: Codex example gallery
- Goal: Provide guardrail and signed-policy examples users can preview, activate and test.
- Status: Completed seven-example gallery reachable from Tools/Policy, deterministic guard preview, additive signed activation, no-model SDK preflight evidence and optional real generation.
- Files touched: GovernanceExamples, controller, MainActivity, strings/ids, JVM/native checks, README, architecture and checkpoint.
- Verification: Final verifySample passed 47 JVM checks, both flavor debug/native-test/minified-release builds, lint, SDK integrity and dependency gates. Four new JVM checks prove policy/input blocks prevent provider calls, email redaction changes actual provider input, output denial hides generated phrase, and repeat activation preserves custom/narrower guards, limits and expiry. Native gallery activation/no-model smoke check compiled, not device-executed. git diff --check passed.
- Blockers/assumptions: No device connected. Examples accumulate restrictions for the demo session; exact literal examples do not establish comprehensive secret/PII/safety coverage. Output preview is separate from postflight and real-model phrase emission is nondeterministic. No dependency or provider additions.


### 2026-10-13 — Everyday AI tools
- Owner: Codex everyday tools
- Goal: Add reusable governed everyday tasks for common users.
- Status: Completed Tools screen with reply drafting, rewriting, summarising, six-language translation, meal ideas and day planning; options, examples, public/internal classification, approved draft copy and cancellation. Tabs scroll horizontally to remain readable; policy creator navigation preserved.
- Files touched: EverydayTools.kt, MainActivity, strings/ids, JVM/native checks, README, architecture and checkpoint.
- Verification: verifySample passed 43 JVM checks, both flavor debug/native-test/minified release APK builds, lint, SDK integrity and dependency gates. Four new JVM checks cover all six governed requests/options, zero provider calls on input denial, output/audit denial, and full UTF-8/option bounds. Native all-tool example/no-model smoke check built, not device-executed. git diff --check passed.
- Blockers/assumptions: No device connected; actual quality/language coverage and native interaction remain device acceptance gates. No new dependency/provider/network use or model download. Drafts are ephemeral; explicit copy uses system clipboard. Image benchmark and other ongoing work preserved.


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

- Follow-up (2026-12-10): Licensing files copied verbatim (blob hashes verified) from codex/public-community-20261210: LICENSE (PolyForm Small Business 1.0.0), ADDITIONAL_PERMISSIONS.md, NOTICE, LICENSING.md, THIRD_PARTY.md, release-policy.json, third-party/ (7 files). Not adapted: they reference files absent here (CONTRIBUTING.md, docs/SDK_SETUP.md, docs/runtime-coordinates.txt, verifyPublicDependencies) and describe a source-only sample without LiteRT/ML Kit/coroutines 1.11.0, unlike this branch (docs/licenses/*). Uncommitted.
