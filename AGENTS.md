# Public sample contributor guidance

Read README.md, SECURITY.md, LICENSING.md, community-sdk.lock.json and docs/PUBLIC_SCOPE.md. Preserve the pinned runtime-independent SDK boundary and existing grants/notices. Changes must use the governed SDK; no direct provider calls, scripted user-facing model answers, implicit cloud fallback, raw streaming or content in default audit events. Keep host identity/provenance assertions explicit.

Use synthetic data in tests only. Maintain source/reference bounds, lifecycle cancellation and reviewed export snapshots. Do not commit local build state, documents, checkpoints, credentials, APKs, runtime binaries or weights. Run verifySample, source/APK checks and the pinned secret scanner. Publication/visibility requires a separate owner decision; this candidate has no publishing automation.
