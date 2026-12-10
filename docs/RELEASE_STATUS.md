# Source candidate verification — 10 December 2026

Sample 0.7.0-preview.1 targets the independently obtained public SDK 0.1.0-preview.5, commit 9f417bbd287338a9fcf87b5ec9a144e3542e37f4. This document describes the source-only candidate, not publication authorization or binary redistribution clearance.

- Fresh public SDK checkout matched the released source archive byte-for-byte and built all seven runtime-independent Maven modules.
- A fresh sample clone built against that external SDK: 60 JVM application checks passed; debug and minified release APKs, native UI test APK compilation and both lint variants passed. No private SDK bundle or source checkout was used.
- Debug/release APK inspection found no native libraries, model files or network/SMS/audio/gallery permissions. APKs are inspected build outputs only and are excluded from publication.
- Missing SDK, SDK located within the sample tree and development-version metadata were rejected. Source-only release gating rejected APK distribution permission.
- Source boundary, exact SDK lock, official wrapper pin, root license/notices, DCO script self-test and read-only CI YAML checks passed. Gitleaks 8.30.1 checksum verification and candidate tree/history scans passed with no findings; the final archive is scanned separately at packaging.
- SDK code, SDK archives/binaries and private development history are absent from the source tree. The only source-snapshot binary is the reviewed official Gradle wrapper.
- GitHub-hosted CI passed source, Android and source-release readiness for the code commit recorded in [release-evidence.json](release-evidence.json). The private preparation branch is codex/public-community-20261210. The subsequent evidence-only update does not change the verified app tree. No connected device was available; native UI execution, actual runtime/model quality and Android file-provider behavior are not established by compilation.
- Root license and source-only distribution disposition are recorded. No new Kotlin BSL, native/runtime/model or APK redistribution exception is granted. Consumers obtain SDK/dependency components independently and review their retained upstream terms.
- The reciprocal community README link is prepared as a patch. It is not applied before public sample availability. The original sample repository remains private.

See PUBLISHING.md for the safe clean-history handoff. Final owner review and publication authorization remain separate from preparation.
