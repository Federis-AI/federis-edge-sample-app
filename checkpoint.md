# Federis Edge sample app checkpoint

## Active Work

## Completed Work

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
