# Architecture and trust boundaries

The app consumes the seven runtime-independent SDK modules at 0.1.0-preview.5 from an externally located Maven repository independently obtained/built from the pinned public community repo. No SDK source/archive/binary is copied into this sample repository. The SDK owns policy, guards, authorization/routing, bounded buffered inference, resource checks and audit; the host owns UI, runtime integration and file actions.

`ShowcaseAndroidFactory` creates Android Keystore signing/encrypted stores and an explicitly app-asserted demo identity. `ShowcaseController` serializes SDK calls and signed example updates. `HostRuntimeFactory` is a host-supplied interface: only its adapter's callback is invoked by SDK HostLocalProvider after preflight. No default engine, native library, weights or scripted model is present. Default permissions exclude network and sensitive inbox/audio access.

`EnterpriseWorkflows` composes actual notes or bounded keyword-selected policy excerpts. Only approved output with valid section/reference shape can become a report. IDs establish source existence, not entailment. `EnterpriseSession` uses revisions to invalidate stale output and export approvals; `EnterpriseScreen` offers session-only text and explicit bounded UTF-8 import/export. Selected file providers can be cloud-backed. Employee edits are distinguished from approved model text; exports are app-owned file actions, not SDK-audited enterprise writes.

`SmsFinanceScreen` is compiled with SMS_INBOX_ENABLED=false and the manifest declares no SMS permission. User-pasted alerts are transient and conservatively parsed; arithmetic uses BigDecimal. Totals reflect recognized alerts and received/user-assigned dates, not reconciled statements or balances.

The user-facing app links no fake adapter. `checks/` contains deterministic providers for regression verification. They do not demonstrate real model quality, broad moderation or physical compatibility. Host runtime provenance, enterprise authentication/policy authority, mandatory auditable connector actions, Android provider behavior and device acceptance remain host integration gates.
