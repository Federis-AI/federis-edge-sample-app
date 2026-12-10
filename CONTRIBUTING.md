# Contributing

Use synthetic, minimal examples. Do not include customer/employee data, prompts, private logs, models, credentials or third-party code without rights. Report security issues using SECURITY.md.

Follow the community project's source-available licensing model. AI Arsenal Private Limited must approve the inbound contribution process and each contributor's rights before code/doc changes are accepted. DCO sign-off (`git commit -s`) is required but is not itself a grant of commercial relicensing authority. No external submission is automatically accepted or merged.

Build with the pinned public SDK and run the README checks. Test denial before provider invocation, suppressed output on failure, audit fail-closed, cancellation and offline behavior. Preserve the control-plane/runtime boundary and source/reference limitations. Do not introduce dependencies, runtimes, weights or backend services without an exact license and privacy review. Never publish packages or change visibility as incidental setup.
