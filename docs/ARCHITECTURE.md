# Sample Application Architecture

Independent native Android application (`com.federis.edge.sample`, version `0.7.0`) consuming external **`0.1.0`** binary artifacts from [Federis-AI/federis-edge-community](https://github.com/Federis-AI/federis-edge-community) via `FEDERIS_SDK_MAVEN_REPO` or `-PfederisSdkMavenRepo`. No SDK sources are compiled by this app, and no app sources are compiled by the SDK.

## Component Overview

| Layer / File | Role |
| :--- | :--- |
| **External SDK Control Plane (`com.federis.edge:*`)** | Signed policy verification, anti-rollback watermarks, guards, route/resource admission, encrypted Keystore storage, encrypted SQLite vector DB, and encrypted audit (`core`, `platform`, `catalog`, `rag`, `vector`) |
| **Host App UI ([`MainActivity.kt`](../app/src/main/kotlin/com/federis/edge/MainActivity.kt), `ModelCatalogScreen.kt`, `Ui.kt`)** | Screens (`Try SDK`, `Policy`, `Audit`, `Models`, `Tools`), SAF file import/discovery, SHA-256 verification, Hugging Face catalog UI, vector DB management |
| **App-Owned Runtime Adapter (`LiteRtRuntime.kt`, `DevicePerformance.kt`, `HubTokenStore.kt`)** | `LoadedDeviceRuntime` (`ManagedLocalRuntime` over `com.google.ai.edge.litertlm:litertlm-android:0.18.0`), `LocalModelLoader`, bandwidth calibration store, Keystore-encrypted Hub token storage |
| **Optional Gemini Nano (`-PenableGeminiNano=true`)** | Held-out `com.federis.edge:mlkit:0.1.0` adapter wired via `src/geminiNano` (default builds use `src/noGeminiNano` and contain zero ML Kit code) |
| **Network Flavors (`offline` / `online`)** | `offline` (default) strips `INTERNET`; `online` enables Hugging Face catalog/downloads after explicit in-app checkbox consent |
| **Deterministic Checks ([`Checks.kt`](../checks/src/main/kotlin/com/federis/edge/sample/checks/Checks.kt))** | Compiles the shared production `ShowcaseController` and validates `40` app scenarios using deterministic test-only runtimes |

All model execution goes through `FederisEdge`: `LiteRtRuntime` is reached strictly via SDK `HostLocalProvider` / `ModelProvisioner.configureModel` after policy, guard, identity/context, and preflight audit checks succeed. No raw streaming text reaches the UI, no model weights are bundled or implicitly downloaded, and production policy authority + provider/model provenance remain host responsibilities.

## Everyday Text Tools (`EverydayTool`)

`EverydayTool` is a shared bounded request builder for six local workflows (`Reply helper`, `Improve my writing`, `Summarise text`, `Translate`, `Meal ideas`, `Plan my day`). Task options and classifications (`public`/`internal`) are allowlisted, and full prompts stay bounded (1,600 UTF-8 bytes input / 2,048 bytes full prompt) before execution. `MainActivity` keeps drafts/results ephemeral in activity memory and delegates generation to `ShowcaseController.run(APPROVED, request)`. Only `Completion.Approved` text can be displayed or copied; denials return sanitized reason codes.

## Governance Example Gallery (`GovernanceExample`)

`GovernanceExample` provides 7 synthetic guardrail and signed policy examples computed over the active signed policy. `ShowcaseController.activateExample` serializes signing/activation with requests, retains mandatory guards, intersects allowed purposes/classifications, preserves expiry, and narrows input bounds. SDK rule evaluation and atomic policy activation remain authoritative. In-UI guard previews inspect single candidate inputs deterministically (`evaluate` is advisory without model execution; `run` executes full buffered generation). Activated examples accumulate only for the current demo session and represent synthetic demonstrations rather than comprehensive content moderation.
