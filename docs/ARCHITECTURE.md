# Sample application architecture

Independent native Android application. `app` owns screens, explicit file provisioning, the runtime registry, demonstration signing/identity and adapters. `checks` compiles the production shared controller and validates 24 app scenarios with deterministic test-only runtimes. The application and checks consume `com.federis.edge` artifacts through the sibling SDK Gradle composite build. No SDK sources are copied into this app, and no app sources are compiled by the SDK.

All inference is initiated through FederisEdge. LiteRT is a separately versioned SDK adapter; ML Kit is included only in this project’s optional flavor, under documented development exceptions. No raw streaming text reaches the UI. No model weights are bundled or implicitly downloaded. Production policy authority and provider/model provenance remain host responsibilities.
