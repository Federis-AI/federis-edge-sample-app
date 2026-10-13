# Federis Edge — Agent instructions

## Coordination (mandatory)
Read `checkpoint.md` before any task. Add your own entry under Active Work, keep status/files/blockers current, then move it to Completed Work with actual verification. Never rewrite another agent's entry. Preserve unrelated changes. Use Federis AI / Federis Edge in new product wording.

## Product mandate
Build an embeddable Android and iOS AI governance SDK. App developers access on-device SLMs and cloud LLMs through Federis methods and configuration. The core owns governance, policy decisions, guardrails, routing and audit; model execution belongs to replaceable adapters. “Complete governance” is a product objective, never a claim that all unsafe content or compromised-device bypasses are prevented.

## Architecture and licensing (mandatory)
- Keep the SDK a control plane, not a bundled inference/infrastructure stack.
- Use dependency inversion and config-driven providers. No provider calls outside the governed pipeline.
- Local inference is a host-supplied runtime behind an interface; never embed or vendor its source or model weights in core. Optional runtime packages remain separately versioned dependencies and require a license review.
- Infrastructure integrations must be separately deployable, API-based and replaceable. No backend service is mandatory for offline local inference.
- Core and distributable dependencies: Apache-2.0, MIT or BSD only. Reject GPL in core. AGPL and SSPL only as external services, never linked, embedded or shipped in the SDK. Stop dependency additions when licenses are unclear and document the specific uncertainty.
- Model weights have separate licenses and distribution terms. Gemma is an example target, not an approved bundled dependency; review the exact model/version/license before downloads or redistribution.
- Prefer approved Apache/CNCF integrations where appropriate: OPA, OpenTelemetry, Keycloak, SPIFFE/SPIRE; search, storage and inference services are optional external adapters. Do not introduce a server stack into the mobile core.

## Governance invariants
- Validate configuration before use. Unknown providers/rules, missing guards, expired policy, guard failure and audit-write failure deny execution or delivery according to the mandatory audit stage.
- Enforce identity/context, purpose, model/provider allowlists, data classification, network restrictions and resource limits before inference. Treat app-supplied identity/classification as assertions with explicit trust levels.
- Inspect input before any provider sees it; inspect the final output before the app sees it. Any transformed input must be re-evaluated. MVP is buffered completion; do not expose raw streaming tokens.
- No implicit local-to-cloud fallback, prompt transmission, telemetry upload or remote policy dependency. A configured switch still requires per-request authorization and all preflight checks.
- Never store prompts, responses, secrets or raw personal data in default audit events. No static provider secrets in app bundles. Use host credential callbacks and a backend token broker for cloud production use.
- Signed, versioned, bounded-lifetime policy bundles; pinned verification keys, rollback protection and documented offline expiry behavior. Runtime config may narrow policy but cannot weaken a signed restriction.
- Audit events require policy version, request ID, decision/reason codes, provider/model identity and timing. Persistence is pluggable, encrypted via platform storage, bounded and explicit about dropped/full queues.
- Cancellation, timeouts, memory, battery and concurrency limits are part of correctness. Never retry a paid cloud request blindly.
- Fail closed, least privilege, zero trust, KISS, DRY, SOLID and atomic persistence where needed.

## Delivery discipline
Read `README.md`, `docs/ARCHITECTURE.md`, `docs/SECURITY.md` and `docs/ROADMAP.md`. Native Android Kotlin and iOS Swift are proposed first targets; record language/runtime decisions in ADRs before introducing a toolchain. No claim of device compatibility, safety coverage, production readiness or license clearance without evidence.
Implement one executable vertical slice at a time, with meaningful tests and an example. Test blocked calls never reach the provider, output never leaks on denial, offline mode never uses network, and policy/audit failures fail closed. Use fake adapters first; real model tests require separately obtained models and physical-device evidence. Run relevant checks and update the checkpoint. Do not publish packages, create remote repositories or upload sensitive data as incidental setup.
