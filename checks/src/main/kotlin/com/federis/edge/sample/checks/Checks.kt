package com.federis.edge.sample.checks

import com.federis.edge.*
import com.federis.edge.sample.*
import kotlinx.coroutines.*
import java.io.*
import java.nio.file.Files
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator

private fun ecKey(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
private fun aesKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
private fun signed(policy: Policy, key: KeyPair, keyId: String = "authority"): SignedPolicyBundle {
    val bytes = PolicyCodec.encode(policy)
    val signature = Signature.getInstance("SHA256withECDSA").apply { initSign(key.private); update(bytes) }.sign()
    return SignedPolicyBundle(keyId, bytes, signature)
}
private fun policy(revision: Long = 1, limits: Limits = Limits(), cloud: Boolean = false): Policy {
    val now = System.currentTimeMillis()
    return Policy(revision, now - 1000, now + 60_000,
        if (cloud) listOf(Route("remote", "broker", "cloud-model", ProviderKind.CLOUD, "https://broker.example/generate")) else listOf(Route("local", "runtime", "model", ProviderKind.LOCAL)),
        setOf("demo"), setOf("public"), listOf("input"), listOf("output"), allowNetwork = cloud, limits = limits)
}
private class RecordingProvider(
    override val descriptor: ProviderDescriptor = ProviderDescriptor("runtime", "model", ProviderKind.LOCAL),
    var text: String = "approved", var delayMs: Long = 0, var fail: Boolean = false,
    var receipt: ProviderReceipt = ProviderReceipt(descriptor.id, descriptor.modelId, 1)
) : ModelProvider {
    val calls = AtomicInteger()
    var seenInput: String? = null
    var wasCancelled = false
    override suspend fun execute(invocation: AuthorizedInvocation, output: OutputSink): ProviderReceipt {
        calls.incrementAndGet(); seenInput = invocation.input
        try {
            if (delayMs > 0) delay(delayMs)
            if (fail) error("sensitive provider error")
            output.append(text)
            return receipt
        } catch (e: CancellationException) { wasCancelled = true; throw e }
    }
}
private class ProbeGuard(override val id: String, val handler: (String) -> GuardDecision = { GuardDecision.Permit }) : Guardrail {
    override suspend fun inspect(text: String, context: TrustedContext) = handler(text)
}
private class AuditFailure(private val delegate: AuditStore, private val failure: String) : AuditStore {
    override suspend fun append(event: AuditEvent) { if (event.stage == failure) error("storage failure"); delegate.append(event) }
    override suspend fun export(consent: Boolean) = delegate.export(consent)
    override suspend fun close() = delegate.close()
}
private class Clock(var wall: Long = System.currentTimeMillis(), var mono: Long = 1L) : EdgeClock {
    override fun wallMillis() = wall
    override fun monotonicNanos() = mono
}
private class Fixture {
    val directory = Files.createTempDirectory("federis-edge-checks").toFile()
    val signing = ecKey()
    val encryption = aesKey()
    var verifierClock: EdgeClock = SystemEdgeClock
    fun encrypted(name: String): EncryptedBlobStore = EncryptedBlobStore(FileAtomicBlobStore(directory, name), encryption, name)
    fun verifier() = SignedPolicyVerifier(mapOf("authority" to signing.public), encrypted("policy"), verifierClock)
    val audit = EncryptedAuditStore(encrypted("audit"))
    val provider = RecordingProvider()
    suspend fun sdk(
        policy: Policy = policy(),
        config: EdgeConfig = EdgeConfig(if (policy.allowNetwork) "remote" else "local", policy.routes.map { it.id }.toSet(), setOf("demo"), setOf("public"), offline = !policy.allowNetwork),
        guards: Map<String, Guardrail> = mapOf("input" to ProbeGuard("input"), "output" to ProbeGuard("output")),
        providers: Map<String, ModelProvider> = mapOf(provider.descriptor.id to provider),
        context: ContextResolver = ContextResolver { TrustedContext(Assurance.SERVER_VERIFIED, setOf("demo"), setOf("public")) },
        resources: ResourceProbe = ResourceProbe { ResourceState(Long.MAX_VALUE, 100) },
        audit: AuditStore = this.audit,
        bundle: SignedPolicyBundle = signed(policy, signing)
    ) = FederisEdge.initialize(config, bundle, verifier(), providers, guards, context, resources, audit, verifierClock)
}
private fun denied(result: Completion, reason: Reason) {
    check(result is Completion.Denied && result.reason == reason) { "Expected $reason, got $result" }
}
private suspend fun fails(reason: Reason, action: suspend () -> Unit) {
    try { action(); error("Expected $reason") } catch (e: EdgeException) { check(e.reason == reason) { "Expected $reason, got ${e.reason}" } }
}
private suspend fun showcase(f: Fixture, captionOutput: String? = null): Pair<ShowcaseController, RuntimeProbe> {
    val probe = RuntimeProbe()
    val signer = ShowcaseSigner { signed(it, f.signing) }
    val p = ShowcaseDefinition.policy(1, System.currentTimeMillis())
    val bundle = signer.sign(p)
    val gate = ShowcaseAuditGate(f.audit)
    val provider = HostLocalProvider("showcase-local", "scripted-model", if (captionOutput == null) ScriptedShowcaseRuntime(probe) else LocalRuntime { input, _, output ->
        probe.calls.incrementAndGet(); probe.lastInput = input; output.append(captionOutput); 1
    })
    val sdk = FederisEdge.initialize(ShowcaseDefinition.config(), bundle, f.verifier(), mapOf("showcase-local" to provider), ShowcaseDefinition.guards(),
        ShowcaseDefinition.contexts(), ResourceProbe { ResourceState(Long.MAX_VALUE, 100) }, gate)
    return ShowcaseController(sdk, p, bundle, signer, f.audit, gate, probe) to probe
}
private var passed = 0
private suspend fun test(name: String, action: suspend (Fixture) -> Unit) {
    val fixture = Fixture()
    try { action(fixture); passed++; println("PASS $name") } finally { fixture.directory.deleteRecursively() }
}
fun main() = runBlocking {
    test("catalog selection keeps existing guards permissions and expiry") { f ->
        val probe = RuntimeProbe()
        val signer = ShowcaseSigner { signed(it, f.signing) }
        val initial = DeviceRuntimeRegistry.policy(1, System.currentTimeMillis())
        val bundle = signer.sign(initial)
        val gate = ShowcaseAuditGate(f.audit)
        val sdk = FederisEdge.initialize(DeviceRuntimeRegistry.config(), bundle, f.verifier(), DeviceRuntimeRegistry(probe).providers(),
            ShowcaseDefinition.guards(), ShowcaseDefinition.contexts(), ResourceProbe { ResourceState(Long.MAX_VALUE, 100) }, gate)
        val controller = ShowcaseController(sdk, initial, bundle, signer, f.audit, gate, probe, realDevices = true)
        val rule = SamplePolicyEditor.block("Private text", GuardTarget.INPUT, "private-code", true)
        controller.createAndActivatePolicy(PolicyEditorDraft.from(initial).copy(purposes = setOf("assistant")), listOf(rule))
        val before = controller.currentPolicy()
        val provider = HostLocalProvider("hf.pinned-provider", "hf.pinned-model", LocalRuntime { _, _, output -> probe.calls.incrementAndGet(); output.append("catalog output"); 1 })
        controller.configureCatalogProvider(provider)
        check(controller.currentPolicy().purposes == before.purposes && controller.currentPolicy().expiresAtMillis == before.expiresAtMillis)
        denied(controller.run(ShowcaseScenario.APPROVED, Request("private-code", "assistant", "public")).completion, Reason.GUARD_BLOCKED)
        check(probe.calls.get() == 0)
        val result = controller.run(ShowcaseScenario.APPROVED).completion as Completion.Approved
        check(result.modelId == "hf.pinned-model" && result.providerId == "hf.pinned-provider" && probe.calls.get() == 1)
        // Subsequent editor activation must retain the selected catalog identity, not reset to an unloaded placeholder.
        controller.createAndActivatePolicy(PolicyEditorDraft.from(controller.currentPolicy()), listOf(rule))
        check((controller.run(ShowcaseScenario.APPROVED).completion as Completion.Approved).modelId == "hf.pinned-model")
        controller.close()
    }
    test("catalog selection cannot silently restore a forbidden route") { f ->
        val (controller, _) = showcase(f)
        val before = controller.currentPolicy()
        val provider = HostLocalProvider("hf.new-provider", "hf.new-model", LocalRuntime { _, _, _ -> error("Must not execute") })
        fails(Reason.POLICY_DENIED) { controller.configureCatalogProvider(provider) }
        check(controller.currentPolicy() == before); controller.close()
    }
    test("editor created block guard prevents provider calls") { f ->
        val (controller, probe) = showcase(f)
        val draft = PolicyEditorDraft.from(controller.currentPolicy())
        val rule = SamplePolicyEditor.block("Private text", GuardTarget.INPUT, "private-code", true)
        controller.createAndActivatePolicy(draft, listOf(rule))
        val report = controller.run(ShowcaseScenario.APPROVED, Request("PRIVATE-CODE", "assistant", "public"))
        denied(report.completion, Reason.GUARD_BLOCKED); check(probe.calls.get() == 0)
        check(controller.currentAuthoredGuards().single().definition.id == rule.definition.id); controller.close()
    }
    test("editor output guard hides generated content") { f ->
        val (controller, probe) = showcase(f, "TOP: private-code\nBOTTOM: hidden")
        val rule = SamplePolicyEditor.block("Output", GuardTarget.OUTPUT, "private-code", true)
        controller.createAndActivatePolicy(PolicyEditorDraft.from(controller.currentPolicy()), listOf(rule))
        val report = controller.run(ShowcaseScenario.APPROVED)
        denied(report.completion, Reason.GUARD_BLOCKED); check(probe.calls.get() == 1); controller.close()
    }
    test("editor redaction reaches provider only as transformed input") { f ->
        val (controller, probe) = showcase(f)
        val rule = SamplePolicyEditor.redact("Redact", GuardTarget.INPUT, "private-code", "[hidden]")
        controller.createAndActivatePolicy(PolicyEditorDraft.from(controller.currentPolicy()), listOf(rule))
        val report = controller.run(ShowcaseScenario.APPROVED, Request("private-code", "assistant", "public"))
        check(report.completion is Completion.Approved && probe.lastInput == "[hidden]"); controller.close()
    }
    test("editor policy permissions apply and invalid drafts preserve policy") { f ->
        val (controller, probe) = showcase(f)
        val draft = PolicyEditorDraft.from(controller.currentPolicy()).copy(purposes = setOf("assistant"))
        controller.createAndActivatePolicy(draft, emptyList())
        val before = controller.currentPolicy()
        denied(controller.run(ShowcaseScenario.SUPPORT).completion, Reason.POLICY_DENIED); check(probe.calls.get() == 0)
        fails(Reason.CONFIG_INVALID) { controller.createAndActivatePolicy(draft.copy(lifetimeMinutes = 1441), emptyList()) }
        fails(Reason.CONFIG_INVALID) { controller.createAndActivatePolicy(draft.copy(routeIds = setOf("cloud")), emptyList()) }
        check(controller.currentPolicy() == before); controller.close()
    }
    test("editor cannot remove mandatory baseline guards") { f ->
        val (controller, probe) = showcase(f)
        controller.createAndActivatePolicy(PolicyEditorDraft.from(controller.currentPolicy()), emptyList())
        denied(controller.run(ShowcaseScenario.INPUT_BLOCKED).completion, Reason.GUARD_BLOCKED)
        check(probe.calls.get() == 0 && !controller.currentPolicy().allowNetwork); controller.close()
    }

    test("meme approved captions use governed provider and strict format") { f ->
        val (controller, probe) = showcase(f, "TOP: Just one quick meeting\nBOTTOM: Three coffees later")
        val result = MemeCreator.create(controller, "A meeting that never ends")
        check(result == MemeResult.Ready(MemeCaptions("Just one quick meeting", "Three coffees later")))
        check(probe.calls.get() == 1 && probe.lastInput!!.contains("A meeting that never ends"))
        check(controller.auditRecords(true).last().stage == "terminal")
        controller.close()
    }
    test("meme blocked input never reaches runtime") { f ->
        val (controller, probe) = showcase(f, "TOP: Hidden\nBOTTOM: Hidden")
        check(MemeCreator.create(controller, "demo-block-input") is MemeResult.Denied)
        check(probe.calls.get() == 0); controller.close()
    }
    test("meme output and terminal audit denials expose no captions") { f ->
        val (controller, probe) = showcase(f, "TOP: demo-restricted-output\nBOTTOM: Hidden")
        check(MemeCreator.create(controller, "A coffee break") is MemeResult.Denied)
        check(probe.calls.get() == 1)
        controller.close()
    }
    test("meme terminal audit failure withholds valid captions") { f ->
        val (controller, _) = showcase(f, "TOP: Morning\nBOTTOM: Coffee")
        val report = controller.run(ShowcaseScenario.TERMINAL_AUDIT_FAILURE, MemeCreator.request("Coffee"))
        check(MemeCreator.result(report.completion) == MemeResult.Denied(Reason.AUDIT_UNAVAILABLE.name))
        controller.close()
    }
    test("meme malformed output and oversized Unicode input rejected") { _ ->
        for (text in listOf("An explanation", "TOP: Fine\nBOTTOM: Fine\nExtra", "TOP: \nBOTTOM: Fine")) check(MemeCreator.parse(text) == null)
        for (idea in listOf("", "界".repeat(401))) {
            try { MemeCreator.request(idea); error("Invalid idea accepted") } catch (_: IllegalArgumentException) { }
        }
        check(MemeCreator.request("界".repeat(400)).prompt.toByteArray().size <= 2048)
    }
    test("meme accepts model formatting without bypassing approval") { _ ->
        val expected = MemeCaptions("A meeting", "Could be email")
        for (text in listOf("Here is your meme:\n\n**Top:** A meeting\n**Bottom:** Could be email",
            "```text\nTOP: A meeting\n\nBOTTOM: Could be email\n```", "A meeting\nCould be email",
            "1. Top: A meeting\n2. Bottom: Could be email")) check(MemeCreator.parse(text) == expected)
        val long = MemeCreator.parse("TOP: ${"W".repeat(120)}\nBOTTOM: Fine")!!
        check(long.top.length == 80 && long.top.endsWith("…"))
        check(MemeCreator.parse("TOP: One\nTOP: Two\nBOTTOM: Three") == null)
    }
    test("automatic model admission keeps memory reserve and exact identity") { _ ->
        val file = 2L * 1024 * 1024 * 1024
        check(AutoModelSelection.fits(file, file + file / 2 + AutoModelSelection.RESERVE_BYTES, false))
        check(!AutoModelSelection.fits(file, file, false))
        check(!AutoModelSelection.fits(file, Long.MAX_VALUE, true))
        check(AutoModelSelection.identify("gemma-4-E2B-it.litertlm") == DeviceModel.E2B)
        check(AutoModelSelection.identify("untrusted-model.litertlm") == null)
    }
    test("everyday tools generate through real governance and selected options") { f ->
        val (controller, probe) = showcase(f, "Reviewed draft")
        for (tool in EverydayTool.entries) {
            val request = tool.request(tool.example, tool.options.last(), "internal")
            check(request.purpose == "assistant" && request.classification == "internal" && request.routeId == null)
            val result = controller.run(ShowcaseScenario.APPROVED, request)
            check((result.completion as Completion.Approved).text == "Reviewed draft")
            check(probe.lastInput!!.contains(tool.example) && probe.lastInput!!.contains(tool.options.last()))
        }
        check(probe.calls.get() == EverydayTool.entries.size)
        check(controller.auditRecords(true).count { it.stage == "terminal" } == EverydayTool.entries.size)
        controller.close()
    }
    test("everyday blocked inputs never reach local provider") { f ->
        val (controller, probe) = showcase(f, "Hidden")
        for (tool in EverydayTool.entries) {
            val result = controller.run(ShowcaseScenario.APPROVED, tool.request("demo-block-input"))
            denied(result.completion, Reason.GUARD_BLOCKED)
        }
        check(probe.calls.get() == 0); controller.close()
    }
    test("everyday output and audit failures withhold drafts") { f ->
        val (controller, probe) = showcase(f, "demo-restricted-output")
        denied(controller.run(ShowcaseScenario.APPROVED, EverydayTool.REPLY.request("Say hello")).completion, Reason.GUARD_BLOCKED)
        val before = probe.calls.get()
        denied(controller.run(ShowcaseScenario.PREFLIGHT_AUDIT_FAILURE, EverydayTool.PLAN.request("Clean the kitchen")).completion, Reason.AUDIT_UNAVAILABLE)
        check(probe.calls.get() == before)
        denied(controller.run(ShowcaseScenario.TERMINAL_AUDIT_FAILURE, EverydayTool.SUMMARY.request("Meeting tomorrow")).completion, Reason.AUDIT_UNAVAILABLE)
        controller.close()
    }
    test("everyday options and UTF8 bounds validated before inference") { _ ->
        for (tool in EverydayTool.entries) {
            for (bad in listOf("", "界".repeat(534))) {
                try { tool.request(bad); error("Invalid input accepted") } catch (_: IllegalArgumentException) { }
            }
            for (option in tool.options) check(tool.request("界".repeat(533), option).prompt.toByteArray().size <= 2048)
            try { tool.request("Hello", "unknown"); error("Unknown option accepted") } catch (_: IllegalArgumentException) { }
            try { tool.request("Hello", classification = "confidential"); error("Unknown classification accepted") } catch (_: IllegalArgumentException) { }
        }
    }
    test("gallery policy examples block real requests without provider calls") { f ->
        val (controller, probe) = showcase(f, "Approved")
        for (example in listOf(GovernanceExample.PUBLIC_ONLY, GovernanceExample.PURPOSE, GovernanceExample.SIZE, GovernanceExample.OFFLINE, GovernanceExample.SECRET)) {
            controller.activateExample(example)
            check(!controller.evaluate(example.request).decision.allowed)
            check(controller.run(ShowcaseScenario.APPROVED, example.request).completion is Completion.Denied)
        }
        check(probe.calls.get() == 0); controller.close()
    }
    test("gallery redaction transforms actual provider input and previews without inference") { f ->
        val (controller, probe) = showcase(f, "Hello")
        val example = GovernanceExample.EMAIL
        val guard = example.guard()!!.definition.createGuard()
        val preview = guard.inspect(example.request.prompt, TrustedContext(Assurance.APP_ASSERTED, setOf("assistant"), setOf("public")))
        check(preview is GuardDecision.Transform && preview.text.contains("[email hidden]"))
        check(probe.calls.get() == 0)
        controller.activateExample(example)
        check(controller.evaluate(example.request).decision.allowed && probe.calls.get() == 0)
        check(controller.run(ShowcaseScenario.APPROVED, example.request).completion is Completion.Approved)
        check(probe.lastInput!!.contains("[email hidden]") && !probe.lastInput!!.contains("sam@example.test"))
        controller.close()
    }
    test("gallery output rule suppresses generated restricted phrase") { f ->
        val (controller, probe) = showcase(f, "demo-private-answer")
        controller.activateExample(GovernanceExample.OUTPUT)
        val result = controller.run(ShowcaseScenario.APPROVED, GovernanceExample.OUTPUT.request)
        denied(result.completion, Reason.GUARD_BLOCKED)
        check(probe.calls.get() == 1 && !result.completion.toString().contains("demo-private-answer"))
        controller.close()
    }
    test("gallery activation preserves custom guards and narrower signed restrictions") { f ->
        val (controller, _) = showcase(f)
        val custom = SamplePolicyEditor.block("Existing custom rule", GuardTarget.INPUT, "private-note", true)
        controller.createAndActivatePolicy(PolicyEditorDraft.from(controller.currentPolicy()).copy(maxInputBytes = 48, classifications = setOf("public")), listOf(custom))
        val before = controller.currentPolicy()
        controller.activateExample(GovernanceExample.SIZE)
        controller.activateExample(GovernanceExample.SECRET)
        controller.activateExample(GovernanceExample.SECRET)
        val after = controller.currentPolicy()
        check(after.limits.maxInputBytes == 48 && after.classifications == setOf("public"))
        check(after.inputGuards.containsAll(before.inputGuards) && after.outputGuards.containsAll(before.outputGuards))
        check(after.expiresAtMillis == before.expiresAtMillis)
        denied(controller.run(ShowcaseScenario.APPROVED, Request("private-note", "assistant", "public")).completion, Reason.GUARD_BLOCKED)
        controller.close()
    }
    val showcaseExpectations = mapOf(
        ShowcaseScenario.APPROVED to (null to 1), ShowcaseScenario.INPUT_BLOCKED to (Reason.GUARD_BLOCKED to 0),
        ShowcaseScenario.REDACTED to (null to 1), ShowcaseScenario.OUTPUT_BLOCKED to (Reason.GUARD_BLOCKED to 1),
        ShowcaseScenario.PURPOSE_DENIED to (Reason.POLICY_DENIED to 0), ShowcaseScenario.CLASSIFICATION_DENIED to (Reason.POLICY_DENIED to 0),
        ShowcaseScenario.OFFLINE_CLOUD to (Reason.NETWORK_FORBIDDEN to 0), ShowcaseScenario.TIMEOUT to (Reason.DEADLINE_EXCEEDED to 1),
        ShowcaseScenario.CANCELLED to (Reason.CANCELLED to 1), ShowcaseScenario.PREFLIGHT_AUDIT_FAILURE to (Reason.AUDIT_UNAVAILABLE to 0),
        ShowcaseScenario.TERMINAL_AUDIT_FAILURE to (Reason.AUDIT_UNAVAILABLE to 1), ShowcaseScenario.GUARD_FAILURE to (Reason.GUARD_UNAVAILABLE to 0),
        ShowcaseScenario.SUPPORT to (null to 1))
    for ((scenario, expected) in showcaseExpectations) test("showcase ${scenario.name}") { f ->
        val (controller, _) = showcase(f); val result = controller.run(scenario)
        if (expected.first == null) check(result.completion is Completion.Approved) else denied(result.completion, expected.first!!)
        check(result.modelCalls == expected.second)
        if (scenario == ShowcaseScenario.REDACTED) check(result.modelInput?.contains("[redacted email]") == true && !result.modelInput!!.contains("alice@example.com"))
        if (scenario == ShowcaseScenario.OUTPUT_BLOCKED) check(!result.toString().contains("demo-restricted-output"))
        controller.close()
    }
    test("showcase signed restriction and restore affect actual requests") { f ->
        val (controller, _) = showcase(f)
        check(controller.run(ShowcaseScenario.SUPPORT).completion is Completion.Approved)
        check(controller.restrictSupport(true).revision == 2L)
        val blocked = controller.run(ShowcaseScenario.SUPPORT); denied(blocked.completion, Reason.POLICY_DENIED); check(blocked.modelCalls == 0)
        controller.restrictSupport(false); check(controller.run(ShowcaseScenario.SUPPORT).completion is Completion.Approved); controller.close()
    }
    test("showcase policy attacks preserve usable active revision") { f ->
        val (controller, _) = showcase(f)
        check(controller.testRollback().rejectedReason == Reason.POLICY_ROLLBACK)
        check(controller.testSignature().rejectedReason == Reason.POLICY_INVALID)
        check(controller.testExpiry().rejectedReason == Reason.POLICY_EXPIRED)
        check(controller.run(ShowcaseScenario.APPROVED).completion is Completion.Approved); controller.close()
    }
    test("showcase audit consent and deletion preserve rollback protection") { f ->
        val (controller, _) = showcase(f); controller.run(ShowcaseScenario.REDACTED)
        fails(Reason.POLICY_DENIED) { controller.auditRecords(false) }
        check(controller.auditRecords(true).size == 2)
        check(!controller.auditRecords(true).toString().contains("alice@example.com"))
        fails(Reason.POLICY_DENIED) { controller.clearAudit(false) }
        check(controller.clearAudit(true) == 2 && controller.auditRecords(true).isEmpty())
        check(controller.testRollback().rejectedReason == Reason.POLICY_ROLLBACK); controller.close()
    }
    test("showcase audit failure switch resets after a request") { f ->
        val (controller, _) = showcase(f)
        denied(controller.run(ShowcaseScenario.TERMINAL_AUDIT_FAILURE).completion, Reason.AUDIT_UNAVAILABLE)
        check(controller.run(ShowcaseScenario.APPROVED).completion is Completion.Approved); controller.close()
    }
    test("showcase user cancellation affects cooperative execution") { f ->
        val (controller, probe) = showcase(f); val work = async { controller.run(ShowcaseScenario.TIMEOUT) }
        while (probe.calls.get() == 0) yield()
        controller.cancel(); denied(work.await().completion, Reason.CANCELLED); controller.close()
    }
    test("showcase advisory evaluates without executing or writing audit") { f ->
        val (controller, _) = showcase(f); val result = controller.evaluate(ShowcaseScenario.APPROVED.request)
        check(result.decision.allowed && result.modelCalls == 0 && controller.auditRecords(true).isEmpty())
        check(controller.evaluate(ShowcaseScenario.INPUT_BLOCKED.request).decision.reason == Reason.GUARD_BLOCKED); controller.close()
    }
    for (model in DeviceModel.entries) test("device route ${model.name} needs explicit activation") { f ->
        val probe = RuntimeProbe(); val registry = DeviceRuntimeRegistry(probe)
        val p = DeviceRuntimeRegistry.policy(1, System.currentTimeMillis())
        val sdk = f.sdk(policy = p, config = DeviceRuntimeRegistry.config(), providers = registry.providers(),
            guards = ShowcaseDefinition.guards(), context = ShowcaseDefinition.contexts())
        denied(sdk.generate(Request("Hello", "assistant", "public", model.route)), Reason.PROVIDER_UNAVAILABLE)
        check(probe.calls.get() == 0); sdk.close()
    }
    test("device switch never executes an inactive model and unload blocks inference") { f ->
        val probe = RuntimeProbe(); val registry = DeviceRuntimeRegistry(probe); var closes = 0
        fun runtime(text: String) = object : LoadedDeviceRuntime {
            override suspend fun generate(input: String, limits: Limits, output: OutputSink): Int { output.append(text); return 1 }
            override suspend fun close() { closes++ }
        }
        val p = DeviceRuntimeRegistry.policy(1, System.currentTimeMillis())
        val sdk = f.sdk(policy = p, config = DeviceRuntimeRegistry.config(), providers = registry.providers(),
            guards = ShowcaseDefinition.guards(), context = ShowcaseDefinition.contexts())
        registry.activate(DeviceModel.E2B, runtime("E2B"))
        check((sdk.generate(Request("Hello", "assistant", "public")) as Completion.Approved).text == "E2B")
        denied(sdk.generate(Request("Hello", "assistant", "public", DeviceModel.E4B.route)), Reason.PROVIDER_UNAVAILABLE)
        check(probe.calls.get() == 1)
        registry.activate(DeviceModel.E4B, runtime("E4B")); check(closes == 1)
        denied(sdk.generate(Request("Hello", "assistant", "public")), Reason.PROVIDER_UNAVAILABLE)
        check((sdk.generate(Request("Hello", "assistant", "public", DeviceModel.E4B.route)) as Completion.Approved).text == "E4B")
        registry.unload(); check(closes == 2)
        denied(sdk.generate(Request("Hello", "assistant", "public", DeviceModel.E4B.route)), Reason.PROVIDER_UNAVAILABLE)
        check(probe.calls.get() == 2); sdk.close()
    }
    test("device guards and audit failures stop loaded runtime or delivery") { f ->
        val probe = RuntimeProbe(); val registry = DeviceRuntimeRegistry(probe)
        registry.activate(DeviceModel.E2B, object : LoadedDeviceRuntime {
            override suspend fun generate(input: String, limits: Limits, output: OutputSink): Int { output.append("demo-restricted-output"); return 1 }
            override suspend fun close() = Unit
        })
        val gate = ShowcaseAuditGate(f.audit)
        val p = DeviceRuntimeRegistry.policy(1, System.currentTimeMillis())
        val sdk = f.sdk(policy = p, config = DeviceRuntimeRegistry.config(), providers = registry.providers(),
            guards = ShowcaseDefinition.guards(), context = ShowcaseDefinition.contexts(), audit = gate)
        denied(sdk.generate(Request("demo-block-input", "assistant", "public")), Reason.GUARD_BLOCKED)
        gate.failStage = "preflight"
        denied(sdk.generate(Request("Hello", "assistant", "public")), Reason.AUDIT_UNAVAILABLE)
        check(probe.calls.get() == 0); gate.failStage = null
        denied(sdk.generate(Request("Hello", "assistant", "public")), Reason.GUARD_BLOCKED)
        check(probe.calls.get() == 1); registry.unload(); sdk.close()
    }
    println("PASS: $passed sample application checks")
}
