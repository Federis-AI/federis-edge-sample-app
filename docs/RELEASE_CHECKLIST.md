# Source-release checklist

Candidate: sample 0.7.0-preview.1, SDK 0.1.0-preview.5 / 9f417bbd287338a9fcf87b5ec9a144e3542e37f4. Public SDK archive digest and allowed modules are fixed in community-sdk.lock.json.

- Verify first-party rights, current PolyForm/additional grants and retained prior grants; external contributions remain held pending an approved inbound process.
- Keep the release source-only as recorded in release-policy.json. SDK/dependency binaries and APKs are excluded. The exact Kotlin BSL review remains upstream; this sample grants no new exception. Any future APK distribution needs an independent graph/license review.
- Run verify_source.py against the tracked Git tree. Only the official Gradle wrapper binary may be tracked. No private SDK bundle, checkpoints, models, APKs, native libraries or credentials.
- Run scan_secrets.sh over both tree and all history using the checksum-pinned official Gitleaks tool. Scan the unpacked final source archive as well.
- Obtain the SDK independently from the pinned public SDK repo into a separate checkout outside this sample. Validate the external Maven repository using verify_sdk.py. Run verifySample from a fresh local clone, with no private checkout dependencies.
- Run verify_apk.py for debug and minified release. No native libraries/weights, sensitive inbox/audio/gallery or Internet permission.
- Review CI configuration. Local-equivalent checks are not proof GitHub Actions ran. Require its source/android/release-readiness jobs before merging a published candidate.
- Check security contact, contribution policy, notices, known limitations and the community link patch. Enable and verify optional GitHub private reporting/branch protections before claiming them.
- Keep a clean root history and signed-off candidate commit. Do not convert the private development repo's inherited history directly into public history.
- Obtain a final owner publication decision. This candidate has no publishing workflow; no package, APK or remote visibility is changed by its checks.

A source preview does not require a claim of production readiness or universal device/model quality. Real model tests, file-provider behavior, host adapter performance and runtime APK distribution remain separate acceptance gates. No new device evidence is claimed by a host build.
