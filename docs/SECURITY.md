# Security requirements and boundaries

## Trust model
Protect against accidental developer bypass through SDK APIs, unauthorized routing, unsafe prompt transmission, sensitive logs, policy tampering and ordinary provider/guard failures. A hostile host app can invoke its own model/network APIs; an embedded SDK cannot enforce all behavior of its containing process. Rooted/jailbroken or compromised devices can defeat local controls. Server-side authentication, attestation and rate limits are complementary requirements for cloud access.

## Mandatory controls
- Verify signed policy and reject invalid, expired, unsupported or rolled-back bundles. No stale-policy grace by default. Protect minimum revision and signing keys; document clock rollback/offline time handling before implementation.
- Offline local mode prohibits SDK network traffic, including analytics, audit synchronization and implicit runtime downloads. Provision models separately with user consent and integrity verification.
- Production cloud access uses a host backend/token broker with short-lived scoped credentials. Platform secure storage reduces exposure but does not make a distributed permanent API key safe.
- Deny unknown/failed mandatory guards. Buffer output; no delivery before postflight approval and terminal audit acknowledgement.
- Set prompt/output byte limits, token limits where supported, deadlines and concurrency limits. Enforce byte bounds even if a provider ignores token limits.
- Audit metadata only by default. Use bounded encrypted platform storage, retention/deletion rules and atomic writes. Full/unwritable stores deny new work; terminal write failure suppresses output. Do not claim atomicity between a paid remote inference call and local persistence.
- Record policy revision and denial reasons without raw identity, prompts or secret material. Audit digests are not anonymization; default records exclude content hashes.
- Cloud hosts are explicitly permitted, redirects blocked unless independently authorized, TLS validated and HTTP forbidden. Validate adapter-reported model identity against the authorized route.

## Required verification
Blocked preflight produces no provider call; output denial leaks no bytes; missing/expired policy denies; guard crash denies; local mode makes zero network calls; full audit storage denies; cancellation releases resources; configuration cannot weaken signed policy; policy updates cannot roll back; credentials never appear in logs. Test across device restart and platform storage failures.

No claim of certification, tamper-proof storage, universal content safety or complete prevention of data leakage. Maintain measured guard coverage and a license inventory before release. Vulnerability reporting channel and retention defaults must be selected before publishing.

## Current evidence boundary

Android concrete implementations and JVM checks cover signed policy, rollback/time state, encrypted atomic audit, routing, guards, resource admission, cancellation, lifecycle, and localhost HTTPS. High-water wall time and within-process monotonic expiry cannot prove elapsed shutdown time against an attacker-controlled clock. Reinstall/deletion/compromised-host limits remain, and literal demo examples do not establish universal safety or production release readiness. See [../SECURITY.md](../SECURITY.md), [`../README.md`](../README.md#validation-boundary--known-limits), and [`../checkpoint.md`](../checkpoint.md) for current verification records and vulnerability reporting contacts.
