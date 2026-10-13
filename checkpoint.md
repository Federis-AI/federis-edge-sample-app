# Federis Edge sample app checkpoint

## Active Work

## Completed Work

### 2026-10-13 — Independent sample application workspace
- Owner: Codex repository separation
- Goal: Move Android application out of SDK-only repository into sibling project.
- Status: Completed; independent app/checks Gradle build consumes sibling SDK through includeBuild. No remote configured.
- Files touched: app/, checks/, Gradle wrapper/settings/build, README, instructions and docs.
- Verification: verifySample passed: 24 app/controller checks, offline/ML Kit debug and native instrumentation APK builds, clean lint and pinned dependency gate. SDK standalone verifySdk passed 80 checks without sample sources. Application package/version retained; no models, credentials or APKs are tracked. No new device test run.
- Blockers/assumptions: Default SDK checkout ../federis_edge/packages/android, override federisSdkDir supported. License exceptions and physical-model verification limits preserved in docs.
