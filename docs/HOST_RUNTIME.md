# Bring your own local runtime

The community SDK and default sample deliberately include no model engine, weights or native packages. A default install can execute preflight, audit and local arithmetic but cannot generate reports. There is no scripted model result in the user-facing app.

To integrate actual local inference, implement `HostRuntimeFactory` in an independently maintained host module/package that the app can load. Its public no-argument constructor must be available. `open(Context)` returns a `HostRuntimeHandle` with stable `providerId`, exact host-verified `modelId`, `LocalRuntime` and suspendable resource cleanup. Add that reviewed module as a dependency in your own fork/integration and build debug with:

```sh
./gradlew :app:assembleDebug -PlocalRuntimeFactory=your.package.Factory
```

The sample contains the complete interface and loading/error/lifecycle path, not a fake runtime implementation. An invalid/missing factory denies loading. The handle's `LocalRuntime.generate(input, limits, output)` is invoked exclusively through SDK HostLocalProvider, after current policy, input, identity/context and audit checks. Honor cancellation, byte/token/time and memory/battery/concurrency limits; buffer only through OutputSink. Do not issue independent inference, cloud requests, credential use, downloads or raw token delivery outside that pipeline. The app passes only SDK-inspected input; a host may not use this callback as authorization for arbitrary side effects.

The host must independently review exact runtime/model licenses, pin provenance/digests, obtain model files separately with user consent and manage native memory safely. `providerId/modelId` are host assertions, not attestation. Runtime initialization loads resources only; it must not send prompts or run inference. SDK policy is explicitly local and the app declares no Internet permission. Other processes and malicious host integrations remain outside this enforcement boundary.

On Runtime, choose Load configured host runtime, then Tools. Use actual technician notes and Generate from my input; review the service report and sources, edit and save through the system picker. No model yields a disabled generate button, not a no-model report template. File providers and keyboards may have their own privacy/network behavior. No live CRM/HR write or equipment operation occurs.

Release tasks reject a configured factory. That prevents this source candidate's runtime-free checks being mistaken for native redistribution clearance. A real adapter and distributable APK require a separately reviewed dependency graph, notices, host authorization and named-device acceptance; the preview does not approve a particular engine, accelerator or model.
