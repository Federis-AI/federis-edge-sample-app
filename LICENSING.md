# Sample Licensing

First-party **Federis Edge Android Sample** source code (`0.7.0`, copyright **AI Arsenal Private Limited**) is **source-available** (not OSI-approved open source) and adopts the same licensing model as [Federis Edge Community](https://github.com/Federis-AI/federis-edge-community).

## First-Party License Structure

First-party sample code is governed by the unmodified [PolyForm Small Business License 1.0.0](LICENSE) supplemented by [Additional Personal and Independent Developer Permissions](ADDITIONAL_PERMISSIONS.md):

- **Qualifying small businesses:** May use the sample free under [LICENSE](LICENSE).
- **Personal & independent developer use:** Natural persons may use, study, test, and build personal non-business projects under [ADDITIONAL_PERMISSIONS.md](ADDITIONAL_PERMISSIONS.md).
- **Non-qualifying enterprise & commercial use:** The sample is not a commercial sublicense. Non-qualifying organizations must obtain separately executed commercial rights from **AI Arsenal Private Limited** (contact **contact@federis.in**).
- Existing independently valid prior grants are preserved; this does not relicense separate private checkouts or revoke earlier valid grants.

## Upstream SDK & Sample Runtime Dependencies

- **External SDK (`0.1.0`):** Built independently from `Federis-AI/federis-edge-community`, retaining its upstream [LICENSE](LICENSE), [ADDITIONAL_PERMISSIONS.md](ADDITIONAL_PERMISSIONS.md), [NOTICE](NOTICE), and `third-party/` notices.
- **LiteRT-LM & optional ML Kit:** `app/build.gradle.kts` resolves `com.google.ai.edge.litertlm:litertlm-android:0.18.0` for local sample execution (and optional `com.federis.edge:mlkit:0.1.0` only when `-PenableGeminiNano=true`). As documented in [docs/licenses/device-runtimes.md](docs/licenses/device-runtimes.md), native runtime binary redistribution review remains unresolved for `litertlm-android` and Google ML Kit terms apply when opted in.
- **Kotlin `kotlin-stdlib` BSL-1.0 scope:** The upstream SDK has a narrow owner review for three Boost-derived functions in `kotlin-stdlib:2.4.0`; [`release-policy.json`](release-policy.json) excludes binary SDK/dependency/APK redistribution from this source snapshot.

## Source-Only Distribution Policy

- Only source distribution (`scope: "sample-app-source-only"` in [`release-policy.json`](release-policy.json)) is covered here—no APK release, native runtime distribution, or model weight redistribution is authorized without separate review. See [CONTRIBUTING.md](CONTRIBUTING.md) and [THIRD_PARTY.md](THIRD_PARTY.md).
