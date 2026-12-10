# Federis Edge Community Android Sample

A runtime-independent Android host for [Federis Edge Community](https://github.com/Federis-AI/federis-edge-community). This sample pins **SDK 0.1.0-preview.5**, commit `9f417bbd287338a9fcf87b5ec9a144e3542e37f4`. Sample version: **0.7.0-preview.1**. This is a developer preview, not a production, compliance or universal safety certification.

## Build from public sources

Requirements: JDK 17, Python 3.11+, Android SDK platform 36/build-tools 36.0.0, and an appropriate `ANDROID_HOME` or `ANDROID_SDK_ROOT`. No private checkout, credentials or model is needed. Obtain the SDK separately from the community repo as described in [SDK setup](docs/SDK_SETUP.md). This repository contains no SDK code, SDK archive or SDK binaries. Build dependencies are independently resolved; no model or inference engine is downloaded.

```sh
export FEDERIS_SDK_MAVEN_REPO=/path/to/separate/community-sdk/maven
python3 scripts/verify_sdk.py
./gradlew verifySample
python3 scripts/verify_source.py
python3 scripts/verify_apk.py
bash scripts/scan_secrets.sh
```

The SDK Maven repository must be outside the sample tree. `verify_sdk.py` checks all seven public SDK coordinates, metadata, artifacts and retained upstream notices. `community-sdk.lock.json` is the version/commit upgrade boundary; no private development artifacts or moving branches are consumed. CI obtains and builds the public SDK in a separate temporary checkout, never in this sample repository. The default app declares no Internet, SMS, microphone or gallery permissions and contains no native inference libraries or weights.

## What users can do

- **Tools / Field Service Copilot:** enter actual technician notes; with a host runtime, generate and edit a service report, next steps and supervisor handover, then review and save a text document.
- **Sales Visit / Employee Service:** create a report and follow-up from real meeting notes, or answer a question using pasted/imported UTF-8 policy text and bounded keyword retrieval.
- **Policy checks:** run actual SDK preflight without a model, activate signed literal guard/policy examples, and run governed generation when a host runtime is loaded.
- **Audit:** explicitly view encrypted inference metadata without prompt or report content.
- **Transactions:** manually paste financial messages or select explicitly synthetic demo transactions; calculate recognized INR alert totals locally. The standard app cannot read the SMS inbox.

The public build has **no inference engine**. Without an independently supplied runtime, generation is unavailable and no template or scripted model answer is substituted. [Host integration](docs/HOST_RUNTIME.md) explains the supported interface. The default app still demonstrates real preflight denials and deterministic local transaction arithmetic. Synthetic test adapters live only in `checks/` and are not linked into the app.

## Scope, safety and data

[Public scope](docs/PUBLIC_SCOPE.md) describes retained features and excluded private development integrations. Employee input is session-only until explicit file export; transaction parsing and AI answers can be incomplete or wrong. Reference IDs verify source existence, not factual accuracy. Inspect results before use. A chosen document provider may be cloud-backed. Device signing/identity are demonstration assertions, not enterprise authentication. There is no live CRM/HR connector or equipment control.

[Architecture](docs/ARCHITECTURE.md) · [Security and reporting](SECURITY.md) · [Contribution policy](CONTRIBUTING.md) · [Third-party notices](THIRD_PARTY.md) · [Release checklist](docs/RELEASE_CHECKLIST.md).

## Licensing and publication

This sample uses the community project's **source-available PolyForm Small Business 1.0.0** model with [additional personal/developer permissions](ADDITIONAL_PERMISSIONS.md); it is not described as OSI open source. SDK and third-party rights remain independent. Review [LICENSE](LICENSE), [LICENSING.md](LICENSING.md) and the [community SDK terms](https://github.com/Federis-AI/federis-edge-community/blob/9f417bbd287338a9fcf87b5ec9a144e3542e37f4/LICENSING.md) before organizational use.

Release preparation does not authorize publication. `scripts/verify_release.py` enforces a source-only snapshot with no SDK/dependency/APK redistribution permission. Upstream dependency licensing remains separate; no new exception is granted. No workflow changes repository visibility, publishes packages, uploads APKs or deploys services.
