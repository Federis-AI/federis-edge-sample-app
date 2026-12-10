# ADR 0001 — Independent public Android consumer

Date: 10 December 2026
Status: Accepted for the source-only candidate; publication requires the owner decision.

Use the existing native Android Kotlin toolchain: Kotlin 2.4.0, JDK 17, Android API 26 minimum / SDK 36 target, AGP 8.13.0 and checksum-pinned Gradle 8.14.3. The build-only reviewed R8 9.5.23 supports the compiler output; dependency verification pins the third-party build graph. This introduces no new inference runtime or mobile language.

The sample consumes only public community SDK 0.1.0-preview.5. SDK code, source archives and SDK/dependency binaries are not vendored. Users obtain/build the SDK independently in a separate checkout and supply its external Maven path. CI follows the same contract, with its public SDK checkout outside the sample tree. The precise upstream tag/commit and module coordinates are recorded; no private development bundle or implicit version fallback is accepted.

Keep sample-host UI, workflow orchestration, document actions and optional runtime integration separate from the SDK control plane. Report generation uses actual employee inputs and the governed pipeline; a default build with no supplied runtime cannot fabricate a report. Synthetic adapters remain test-only. The default manifest has no network/inbox/microphone/gallery permissions; native engines, weights and privileged private development integrations are excluded.

The release is sample source only with a clean root history, community-aligned first-party terms, notices and a prepared reciprocal link patch. No new BSL exception, SDK/dependency/APK redistribution or public visibility permission is granted. Independently obtained components retain their upstream terms. Private history must remain private when publishing the clean snapshot.
