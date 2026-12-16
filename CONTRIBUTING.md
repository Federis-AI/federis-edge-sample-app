# Contributing to Federis Edge Android Sample

Thank you for contributing to the **Federis Edge Android Sample**, maintained by **AI Arsenal Private Limited**. Bug reports, device verification notes, synthetic test fixtures, and code/doc contributions that preserve the governed SDK architecture are welcome.

> **Data hygiene:** Use minimal synthetic examples only. Never commit customer data, private prompts, Hugging Face tokens, signing keys, credentials, model weights, or APKs. Report vulnerabilities privately via [SECURITY.md](SECURITY.md).

## Table of Contents

- [Code of Conduct](#code-of-conduct)
- [Getting Started](#getting-started)
- [Repository Layout](#repository-layout)
- [Building & Verifying Locally](#building--verifying-locally)
- [Rights Review & DCO Sign-Off](#rights-review--dco-sign-off)
- [Architecture & Dependency Standards](#architecture--dependency-standards)
- [Reporting Issues](#reporting-issues)

## Code of Conduct

By participating in this project, you agree to uphold our [Code of Conduct](CODE_OF_CONDUCT.md).

## Getting Started

1. Discuss major features or dependency changes in an issue first.
2. Fork the repository and create a focused branch (`feat/<topic>`, `fix/<topic>`, or `docs/<topic>`).
3. Obtain and build the external [Federis Edge Community](https://github.com/Federis-AI/federis-edge-community) SDK (`0.1.0`) outside this directory (`packages/android`).
4. Sign every commit using `git commit -s` (`Signed-off-by:` trailer matching the commit author email).

## Repository Layout

| Path | Purpose |
| :--- | :--- |
| [`app/`](app/) | Android sample app (`MainActivity`, `ModelCatalogScreen`, `LiteRtRuntime`, `DevicePerformance`, `HubTokenStore`, `Ui`, `offline`/`online` and Gemini Nano source sets, instrumentation tests) |
| [`checks/`](checks/) | Deterministic JVM verification suite (`40` app checks in `Checks.kt`) |
| [`docs/`](docs/) | Architecture, security boundaries, roadmap, ADRs, and sample runtime license inventories |
| [`third-party/`](third-party/) | Retained upstream SDK dependency license texts and Kotlin stdlib attribution |

## Building & Verifying Locally

```sh
# 1. Build the external 0.1.0 SDK bundle
(cd ../federis-edge-community/packages/android && ./gradlew -PfederisDeveloperPreview=true bundleSdk)
export FEDERIS_SDK_MAVEN_REPO="$(cd ../federis-edge-community/packages/android/build/0.1.0/sdk-bundle/maven && pwd)"

# 2. Verify dependencies, JVM checks, APKs, and lint
./gradlew verifySample --console=plain
```

If you intentionally add or update sample runtime dependencies after license review, refresh [`docs/licenses/sample-runtime-coordinates.txt`](docs/licenses/sample-runtime-coordinates.txt) with `./gradlew writeSampleRuntimeInventory` (and document the review in [`docs/licenses/device-runtimes.md`](docs/licenses/device-runtimes.md)).

## Rights Review & DCO Sign-Off

Contributions follow the [Federis Edge Community](https://github.com/Federis-AI/federis-edge-community) source-available licensing model:
- Sign every commit with `git commit -s` (DCO records provenance, not commercial relicensing authority).
- Disclose any third-party material, co-authors, and employer/client rights for AI Arsenal Private Limited's inbound contributor review before acceptance.
- Keep signed agreements and personal contact/identity evidence off GitHub (send contributor records to **contact@federis.in** if requested).

## Architecture & Dependency Standards

- **Keep inference governed:** All model invocations must pass through `FederisEdge` / `ShowcaseController`. Never add raw streaming output, unguarded provider shortcuts, or implicit local-to-cloud fallback.
- **No bundled weights or secrets:** Never commit `.litertlm`, `.gguf`, `.safetensors`, `.tflite`, APKs, or Hugging Face tokens.
- **Add denial & fail-closed checks:** Test blocked preflight, withheld denied output, audit write failures, and cancellation in `checks/`.
- **Preserve network & runtime separation:** Keep `offline` free of `INTERNET` permission and keep ML Kit (`-PenableGeminiNano=true`) excluded from default builds.
- **Update [`checkpoint.md`](checkpoint.md):** Follow [`AGENTS.md`](AGENTS.md) guidance when recording verification results.

## Reporting Issues

- **Bugs & feature requests:** Include Android device/OS version, flavor (`offline`/`online`), synthetic repro steps, and exact outputs.
- **Security vulnerabilities:** Report privately via [SECURITY.md](SECURITY.md)—never open a public issue.
