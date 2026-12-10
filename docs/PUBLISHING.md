# Publication handoff — no automatic visibility change

The original private sample repository contains historical development material on other refs. A clean candidate branch does not sanitize those other refs or GitHub's retained objects. **Do not simply change the existing private repository to public.**

This candidate starts from a clean root and contains only sample source, source/license metadata and the official Gradle wrapper. The SDK is obtained separately, outside this repository. No SDK source/archive/binaries, native engines, models or APKs are part of the publication artifact.

After technical checks and owner review, choose a publication arrangement explicitly: preserve/archive the existing private development repo under a private archival name and publish the clean source to a freshly created repository with the intended sample name, or publish the clean source under another approved name and adjust reciprocal links. Do not delete or rewrite the private development history as incidental cleanup. Creation/renaming/public visibility remains a separate owner decision; no script here performs it.

Use the reviewed candidate commit and source archive, not a branch export from the private checkout. Verify its hash, source boundary, notices, clean history and CI results. Apply integration/community-readme.patch only after confirming the sample URL is publicly available and its advertised SDK version matches. Keep dependency/runtime/model/APK redistribution excluded; independently obtained SDK and dependency terms still apply to consumers.

GitHub private reporting and branch protections must be enabled/verified by a repository administrator before being claimed. The documented public security contact is a reporting route, not an independently verified response SLA. No automated package publication, deployment, binary asset upload or visibility change is configured.
