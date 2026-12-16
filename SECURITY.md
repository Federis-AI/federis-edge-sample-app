# Security Policy — Federis Edge Sample (`0.7.0`)

## Reporting a Vulnerability

Report suspected vulnerabilities privately for sample **`0.7.0`** (using external SDK **`0.1.0`**):

- **GitHub Private Vulnerability Reporting:** [Report a vulnerability](https://github.com/Federis-AI/federis-edge-sample-app/security/advisories/new) (if enabled on the repository)
- **Email:** **contact@federis.in** with the subject `Federis Edge sample security report` *(best-effort response; no SLA is claimed)*

> **Synthetic data only:** Keep secrets, Hugging Face tokens, private signing keys, customer prompts, model weights, and production logs out of public issues and reports.

## What to Include

- Sample version (`0.7.0`), SDK version (`0.1.0`), commit SHA, and build flavor (`offline`/`online`, and whether `-PenableGeminiNano=true` was used)
- Target device / Android API level and runtime (`LiteRT-LM` or optional Gemini Nano)
- Minimal synthetic reproduction steps
- Expected fail-closed behavior vs. observed behavior and security impact

## Scope

This policy covers:
- First-party Android sample code in [`app/`](app/) and JVM checks in [`checks/`](checks/)
- Build configuration and helper scripts in [`scripts/`](scripts/)

Out of scope / external trust boundaries:
- Upstream Federis Edge SDK source (see [federis-edge-community `SECURITY.md`](https://github.com/Federis-AI/federis-edge-community/blob/main/SECURITY.md))
- Separately acquired runtimes (`com.google.ai.edge.litertlm:litertlm-android`, Google Play services / AICore / ML Kit), model weights, and system file pickers/keyboards

## Security Boundaries & Detailed Controls

See [`docs/SECURITY.md`](docs/SECURITY.md) for the full threat model, mandatory controls, and current evidence boundaries. In brief:
- The default `offline` build strips `INTERNET` permission and makes zero network calls during inference (`online` requires explicit in-app consent for Hugging Face catalog/downloads).
- Device signing keys (`ShowcaseAndroidFactory`) and app-asserted identity demonstrate SDK wiring—not production enterprise authority.
- The SDK cannot sandbox a hostile containing app or guarantee security on rooted/compromised devices.

## Coordinated Disclosure

Do not perform unauthorized testing against third-party systems or hosted Hub endpoints. Maintain confidentiality while maintainers triage, safely reproduce with synthetic inputs, and coordinate remediation.
