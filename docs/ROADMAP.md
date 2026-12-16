# Implementation Roadmap

## 0 — Foundation
Agent instructions, architecture, security boundaries, dependency inventories, and setup verification (`verifyCommunitySdk`, `verifySampleRuntimeDependencies`).

## 1 — Governed Multi-Platform Core
Shared governance fixtures, signed policy bundles, encrypted audit, input/output guards, cancellation, and resource budgets implemented across `federis-edge-community` (Android + Swift).

## 2 — Offline Local Adapter & Device Sample
App-owned `LiteRtRuntime` (`litertlm-android:0.18.0`), optional opt-in Gemini Nano adapter (`-PenableGeminiNano=true`), offline/online flavor separation, device-fit Hugging Face search (`ModelRecommender`), `40` JVM checks, and initial physical Android device validation (see [`../checkpoint.md`](../checkpoint.md) and [`../README.md`](../README.md#validation-boundary--known-limits)). Expanded physical-device generation, E4B/GPU matrix, and sustained stress acceptance remain open.

## 3 — Cloud Adapter
Explicitly configured `com.federis.edge:cloud` / `BrokerCloudProvider` route with short-lived host credentials, endpoint restrictions, TLS enforcement, and zero implicit local-to-cloud fallback (real cloud endpoint validation remains open in this offline-first sample).

## 4 — Policy Integrity & Durable Audit
Signed policy verification, anti-rollback watermark state, expiry handling, encrypted bounded audit, and consented export across restarts and storage failures.

## 5 — Release Hardening & Distribution Gates
Dependency/license review, native binary redistribution clearance for `litertlm-android` (`docs/licenses/device-runtimes.md`), image-generation contract evaluation (`docs/adr/0002-image-generation-benchmark.md`), and owner authorization before any binary/APK publication (see [`../LICENSING.md`](../LICENSING.md) and [`../release-policy.json`](../release-policy.json)).
