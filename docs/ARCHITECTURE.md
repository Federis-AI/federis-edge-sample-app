# Sample application architecture

Independent native Android application. `app` owns screens, explicit file provisioning, the runtime registry, demonstration signing/identity and adapters. `checks` compiles the production shared controller and validates 40 app scenarios with deterministic test-only runtimes. The application and checks consume the external Federis Edge Community SDK `0.1.0-preview.5` binary artifacts from a Maven repository outside this checkout (`FEDERIS_SDK_MAVEN_REPO` or `-PfederisSdkMavenRepo`). No SDK sources are compiled by this app, and no app sources are compiled by the SDK.

All inference is initiated through FederisEdge. LiteRT-LM is an app-owned `LocalRuntime` adapter (`LiteRtRuntime`, a `ManagedLocalRuntime`) reached only through SDK `HostLocalProvider`; the community SDK bundles no engine; Gemini Nano uses the optional held-out SDK adapter `com.federis.edge:mlkit`, compiled in only with `-PenableGeminiNano=true` under documented development exceptions; network access is the separate `online` flavor. No raw streaming text reaches the UI. No model weights are bundled or implicitly downloaded. Production policy authority and provider/model provenance remain host responsibilities.

## Everyday text tools

`EverydayTool` is a shared bounded request builder for six tasks. Task options and classifications are allowlisted; the fully composed prompt is bounded before SDK execution. `MainActivity` owns ephemeral drafts/results and delegates generation to `ShowcaseController.run(APPROVED, request)`, preserving routing, purpose/classification policy, input/output guards, resource admission and audit. Only `Completion.Approved` is shown/copied; denials contain reason codes. No new model adapter, inference runtime or network dependency is introduced.

## Governance example gallery

`GovernanceExample` supplies synthetic requests, bounded guard definitions and policy changes computed from the current signed policy. `ShowcaseController.activateExample` serializes signing/activation with requests, retains existing guard lists, uses intersections for purpose/classification restrictions, preserves expiry and narrows input limits. SDK rule registration and atomic policy activation remain authoritative. UI previews inspect only the individual candidate text; SDK `evaluate` is advisory and `run` performs full buffered generation. Preview/evaluation work without a model. Example restrictions accumulate until fresh demo initialization; they are not production authority or measured broad guard coverage.
