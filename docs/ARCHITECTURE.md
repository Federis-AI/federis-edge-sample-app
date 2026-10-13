# Sample application architecture

Independent native Android application. `app` owns screens, explicit file provisioning, the runtime registry, demonstration signing/identity and adapters. `checks` compiles the production shared controller and validates 30 app scenarios with deterministic test-only runtimes. The application and checks consume `com.federis.edge` artifacts through the validated `sdk/maven` binary repository. SDK source archives are available in the bundle for inspection, but they are not compiled by this app, and no app sources are compiled by the SDK.

All inference is initiated through FederisEdge. LiteRT is a separately versioned SDK adapter; ML Kit is included only in this project’s optional flavor, under documented development exceptions. No raw streaming text reaches the UI. No model weights are bundled or implicitly downloaded. Production policy authority and provider/model provenance remain host responsibilities.

## Meme feature

`MemeCreator` constructs a bounded assistant/public caption request and calls the existing `ShowcaseController` governed generation path. It accepts only `Completion.Approved` and parses approved caption pairs with common markdown and label variations; denials and invalid formatting cannot become rendered results. `MemeRenderer` uses Android Canvas and bounded text layout for two original templates. `MainActivity` owns the idea, template, preview, cancellation and explicit Storage Access Framework PNG export. No provider bypass, added runtime/dependency, model download, or server is introduced. Native rendering/export and real-model caption quality are separate device acceptance gates.

## Everyday text tools

`EverydayTool` is a shared bounded request builder for six tasks. Task options and classifications are allowlisted; the fully composed prompt is bounded before SDK execution. `MainActivity` owns ephemeral drafts/results and delegates generation to `ShowcaseController.run(APPROVED, request)`, preserving routing, purpose/classification policy, input/output guards, resource admission and audit. Only `Completion.Approved` is shown/copied; denials contain reason codes. No new model adapter, inference runtime or network dependency is introduced.

## Governance example gallery

`GovernanceExample` supplies synthetic requests, bounded guard definitions and policy changes computed from the current signed policy. `ShowcaseController.activateExample` serializes signing/activation with requests, retains existing guard lists, uses intersections for purpose/classification restrictions, preserves expiry and narrows input limits. SDK rule registration and atomic policy activation remain authoritative. UI previews inspect only the individual candidate text; SDK `evaluate` is advisory and `run` performs full buffered generation. Preview/evaluation work without a model. Example restrictions accumulate until fresh demo initialization; they are not production authority or measured broad guard coverage.
