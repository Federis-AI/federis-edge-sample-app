# Implementation roadmap

## 0 — Foundation (this setup)
Agent instructions, architecture, contracts, security boundaries, illustrative config and setup validation. Acceptance: files exist and the setup checker passes. This does not validate an SDK or model.

## 1 — Governed fake-provider slice

Progress: Android core/platform/cloud implementations, signed policy and protected audit, a native offline sample, executable checks and ten shared Swift/Android fixtures exist. Android AAR, sample APK and native instrumentation compile. Swift remains a narrower local slice. No device/emulator was available; native instrumentation execution, iOS application parity and physical-device inference remain acceptance gates. This milestone is not complete across both mobile platforms.
Choose native toolchains and minimum OS versions via ADR. Implement initialization, bounded declarative policy, fake identity/provider/guard/audit adapters and buffered `generate`. Build Android and iOS libraries with runnable sample apps. Acceptance: same fixtures pass on both platforms; deny produces zero provider calls; denied output never reaches app; audit failure prevents execution/delivery; budgets and cancellation work. Stop at a reviewed executable slice.

## 2 — Offline local adapter
Select one runtime after current license, supported-device and footprint review; host supplies an independently licensed model such as an appropriate Gemma variant. Implement platform bridges, lifecycle and memory limits. Acceptance: real inference on named physical Android/iOS devices, network-disabled tests, no runtime network calls, observed latency/memory/battery metrics, input/output guard evidence and cancellation tests. Record model/license/version and device matrix.

## 3 — Cloud adapter
Add one explicitly selected API/backend transport, scoped credentials, endpoint restrictions and usage accounting. Acceptance: equivalent public API, governed payload only, blocked requests never transmit, no bundled secrets, redirect/TLS tests, cancellation/deadlines and no unapproved local-to-cloud fallback. Real cloud tests require supplied credentials and explicit budget.

## 4 — Policy integrity and durable audit
Implement signed policy distribution, anti-rollback state, expiry/time behavior, encrypted bounded audit and consented export. Acceptance: offline restart, invalid signature, rollback, clock regression, storage exhaustion and update-during-request tests. No production release before this gate.

## 5 — Release hardening
Dependency/license inventory, native packaging, examples, integration guide, API compatibility policy, threat-model review, device benchmarks and reproducible CI. Choose release license and support policy. Publish only after release authorization. Framework wrappers and carefully governed streaming/tools follow separate milestones.

## Open decisions
Minimum OS versions; Kotlin/Swift versus portable core; exact runtime/model versions; policy signature format and key rotation; trusted identity/attestation; guard coverage and languages; audit retention/size; SDK release license; cloud provider/token broker and service endpoints. Treat these as explicit decisions, not assumed compatibility.
