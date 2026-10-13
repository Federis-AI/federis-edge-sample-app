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
private suspend fun showcase(f: Fixture): Pair<ShowcaseController, RuntimeProbe> {
    val probe = RuntimeProbe()
    val signer = ShowcaseSigner { signed(it, f.signing) }
    val p = ShowcaseDefinition.policy(1, System.currentTimeMillis())
    val bundle = signer.sign(p)
    val gate = ShowcaseAuditGate(f.audit)
    val provider = HostLocalProvider("showcase-local", "scripted-model", ScriptedShowcaseRuntime(probe))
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
