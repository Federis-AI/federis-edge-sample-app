# Architecture

The SDK is a device-side governance control plane. It does not own model training, model weights, inference runtimes or cloud infrastructure.

```mermaid
flowchart TD
  App[Host mobile app] --> API[Federis Edge public SDK]
  API --> Pre[Identity, policy and input guards]
  Pre --> Route[Authorized router]
  Route --> Local[Local model adapter]
  Route --> Cloud[Cloud provider adapter]
  Local --> Runtime[Host-supplied on-device runtime]
  Cloud --> Endpoint[Approved cloud endpoint or host backend]
  Local --> Post[Output guards and policy]
  Cloud --> Post
  Post --> Audit[Durable governance receipt]
  Audit --> Result[Approved result to app]
  Bundle[Verified policy bundle] --> Pre
  Bundle --> Post
```

## Package boundaries
- Core: configuration validation, policy evaluator, request coordinator, routing, guard contracts and audit contracts. No inference engine dependency.
- Android/iOS: lifecycle, secure storage, credential handling, cancellation, clock/network state and public native APIs.
- Adapters: separately versioned local runtime bridges, cloud transports, guards and optional control-plane integrations. The host explicitly registers each adapter; no runtime loading of arbitrary code from config.
- Conformance tests: shared fixtures establish equivalent decisions across native implementations. A portable core may replace duplicated logic only after an ADR and footprint measurements.

## Request lifecycle
Validate initialized state → snapshot verified policy revision → resolve trusted context → authorize purpose/classification/provider/model and network → input guards → re-evaluate any sanitized payload → persist preflight audit → execute adapter with deadline/budgets → buffer bounded output → output guards and post-policy → persist terminal audit → deliver approved result. Denial and provider failure also produce metadata events when storage is available. Audit failure prevents invocation at preflight or result delivery at terminal stage.

Cloud transports enforce destination restrictions, TLS, redirect policy, payload limits and credential scope; network permission in config alone is insufficient authorization. Local adapters must not download models or call the network during inference. Avoid time-of-check/time-of-use changes: use the same policy snapshot throughout a request; explicit revocation may cancel in-flight requests.

## Policy and guard contracts
Define a small bounded declarative policy language before selecting an evaluator. Require deterministic conflict handling with deny precedence, default deny, schema versioning and shared fixtures. OPA is an optional remote integration; do not require a remote engine for offline evaluation. Verification keys, policy digests and minimum revision are platform-protected. Mutable config cannot relax signed policy constraints.

Guard implementation IDs resolve from a host registry; missing or errored mandatory guards deny. Policy specifies ordered checks and permitted redaction. Local guard models are optional host runtimes with their own footprint/license review. Regex checks alone do not constitute complete PII or injection protection.

## Current implementation

Android `core` contains the coordinator, canonical policy codecs, signed verification, rollback/time state and encrypted audit. Android `platform` supplies Keystore, AtomicFile and resource/clock integration. `cloud` is an optional API adapter; The separate sibling `federis_edge_sample_app` consumes SDK artifacts from a validated local Maven bundle and owns UI, model provisioning and ML Kit dependencies. SDK verification does not read application sources. Swift implements a smaller local subset. Shared fixtures exercise the overlapping buffered governance path. See `packages/android/README.md` for concrete APIs and limitations.

## Android app authoring

PolicyAuthoring validates canonical drafts and delegates signing to the host. GuardrailAuthoring creates bounded immutable literal definitions with content-derived IDs referenced by signed policy. Policy/definition activation uses one immutable request registry snapshot and a verified, cancellation-shielded commit; failed candidates preserve active state. The sample owns UI and demonstration signing. See POLICY_GUARDRAIL_AUTHORING.md.

## Optional device-aware catalog

The catalog JVM module owns explicit Hub metadata/provisioning, bounded transfer and local candidate matching; Android platform owns read-only hardware profiling. Core holds only hardware contracts and signed provider activation. Discovery never sees requests/prompts/audit or uploads device profiles. User-selected pinned artifacts require license/network consent, verified completion, an actual host loader and a model-specific signed route. CPU/GPU/NPU runtime declarations and RAM heuristics are not physical compatibility proof. See MODEL_CATALOG.md.

## Local RAG (2026-10-13)

Optional Android local RAG uses separately registered embedding and SLM LOCAL routes through the same governed pipeline. Bounded, session-only classification-scoped indexes and host document access checks live in `rag`, not core. See [RAG design](decisions/0007-offline-local-rag.md).

## Local vector database (2026-10-13)

`RagIndexStore` separates collection storage from governed inference. Optional Android `vector` supplies an encrypted, generation-bound SQLite backend and administrative APIs; default RAG storage remains in memory. See [ADR 0008](decisions/0008-managed-mobile-vector-database.md).
