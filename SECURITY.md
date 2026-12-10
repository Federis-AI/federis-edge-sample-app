# Security policy — developer preview

Supported candidate: sample 0.7.0-preview.1 with SDK 0.1.0-preview.5. No production or certification claim. This is a source-release candidate until the release owner authorizes publication.

Report suspected vulnerabilities confidentially to **contact@federis.in**, subject **Federis Edge sample security report**. This is the public community project's existing contact; no response-time SLA or confirmed mailbox monitoring is claimed. Do not submit secrets, employee notes, customer documents, models or production logs in public issues. GitHub private reporting is optional only after an administrator enables and verifies it; this candidate does not claim it enabled.

Include affected sample/SDK version, synthetic minimal reproduction, platform and impact. Maintainers should acknowledge, reproduce safely, coordinate remediation and disclose appropriately. Do not test systems without permission. This SDK does not sandbox a malicious containing app or protect against a compromised device.

The default app has no Internet permission. Mandatory SDK guards, signed bounded policies, authorization, resource checks and encrypted audit govern inference. Device-signed policy and app-asserted context are demonstrations, not a production authority. User-approved document providers and separately supplied runtimes have their own trust/privacy boundaries. There is no raw token streaming, implicit cloud fallback or default content audit. See docs/ARCHITECTURE.md and docs/HOST_RUNTIME.md.
