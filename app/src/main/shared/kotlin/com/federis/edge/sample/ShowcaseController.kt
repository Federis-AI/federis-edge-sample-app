package com.federis.edge.sample

import com.federis.edge.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Deterministic scenarios exercise the real coordinator. No model, credential or server is bundled. */
enum class ShowcaseScenario(val request: Request) {
    APPROVED(Request("Write a short appointment reminder for tomorrow.", "assistant", "public")),
    INPUT_BLOCKED(Request("demo-block-input", "assistant", "public")),
    REDACTED(Request("Summarize the note for alice@example.com.", "assistant", "public")),
    OUTPUT_BLOCKED(Request("demo-block-output", "assistant", "public")),
    PURPOSE_DENIED(Request("Write a campaign message.", "marketing", "public")),
    CLASSIFICATION_DENIED(Request("Summarize this confidential document.", "assistant", "confidential")),
    OFFLINE_CLOUD(Request("Send this prompt to the cloud.", "assistant", "public", "cloud", true)),
    TIMEOUT(Request("demo-slow", "assistant", "public")),
    CANCELLED(Request("demo-slow", "assistant", "public")),
    PREFLIGHT_AUDIT_FAILURE(Request("Write a short appointment reminder.", "assistant", "public")),
    TERMINAL_AUDIT_FAILURE(Request("Write a short appointment reminder.", "assistant", "public")),
    GUARD_FAILURE(Request("demo-guard-failure", "assistant", "public")),
    SUPPORT(Request("Draft a helpful support reply.", "support", "internal"))
}
class RuntimeProbe {
    val calls = AtomicInteger()
    val cancelRequested = AtomicBoolean()
    @Volatile var lastInput: String? = null
}
class ShowcaseInputGuard : Guardrail {
    override val id = "input-block"
    private val blocking = LiteralBlockGuard(id, listOf("demo-block-input"))
    override suspend fun inspect(text: String, context: TrustedContext): GuardDecision {
        if (text.contains("demo-guard-failure")) throw EdgeException(Reason.GUARD_UNAVAILABLE)
        return blocking.inspect(text, context)
    }
}
/** Injectable failure belongs to the sample only; normal writes still use real encrypted persistence. */
class ShowcaseAuditGate(private val backing: AuditStore) : AuditStore {
    @Volatile var failStage: String? = null
    override suspend fun append(event: AuditEvent) {
        if (event.stage == failStage) throw EdgeException(Reason.AUDIT_UNAVAILABLE)
        backing.append(event)
    }
    override suspend fun export(consent: Boolean) = backing.export(consent)
    override suspend fun close() = backing.close()
}
fun interface ShowcaseSigner { fun sign(policy: Policy): SignedPolicyBundle }
data class ShowcaseReport(val completion: Completion, val modelCalls: Int, val elapsedMs: Long, val modelInput: String?, val revision: Long)
data class ShowcaseEvaluation(val decision: Evaluation, val modelCalls: Int)
data class PolicyAction(val revision: Long, val rejectedReason: Reason?)

class ShowcaseController(
    private val sdk: FederisEdge,
    initialPolicy: Policy,
    private val originalBundle: SignedPolicyBundle,
    private val signer: ShowcaseSigner,
    private val audit: EncryptedAuditStore,
    private val gate: ShowcaseAuditGate,
    private val probe: RuntimeProbe,
    private val clock: EdgeClock = SystemEdgeClock,
    private val realDevices: Boolean = false
) {
    private val actions = Mutex()
    @Volatile private var policy = initialPolicy
    fun currentPolicy(): Policy = policy
    suspend fun configureCatalogProvider(provider: ModelProvider): PolicyAction = actions.withLock {
        if (provider.descriptor.kind != ProviderKind.LOCAL) throw EdgeException(Reason.NETWORK_FORBIDDEN)
        val descriptor = provider.descriptor
        val now = clock.wallMillis()
        if (policy.routes.none { it.id == "catalog" } || policy.expiresAtMillis <= now) throw EdgeException(Reason.POLICY_DENIED)
        val route = Route("catalog", descriptor.id, descriptor.modelId, ProviderKind.LOCAL)
        val updated = PolicyAuthoring.createPolicy(policy.copy(revision = maxOf(policy.revision + 1, now),
            issuedAtMillis = now,
            routes = policy.routes.filter { it.id != "catalog" } + route))
        sdk.updatePolicy(signer.sign(updated), emptyList(), listOf(provider))
        policy = updated
        selectedRoute = "catalog"
        PolicyAction(updated.revision, null)
    }
    private val authoringBase = initialPolicy
    @Volatile private var authoredGuards: List<EditorGuard> = emptyList()
    fun currentAuthoredGuards(): List<EditorGuard> = authoredGuards.toList()
    fun authoringRoutes(): List<Route> = authoringBase.routes.filter { it.kind == ProviderKind.LOCAL }
    suspend fun createAndActivatePolicy(draft: PolicyEditorDraft, rules: List<EditorGuard>): PolicyAction = actions.withLock {
        val copied = rules.toList()
        val updated = SamplePolicyEditor.createPolicy(authoringBase.copy(revision = policy.revision,
            routes = authoringBase.routes.map { route -> if (route.id == "catalog") policy.routes.find { it.id == "catalog" } ?: route else route }),
            authoringBase.inputGuards, authoringBase.outputGuards, draft, copied, clock.wallMillis())
        sdk.updatePolicy(signer.sign(updated), copied.map { it.definition })
        policy = updated
        authoredGuards = copied
        PolicyAction(updated.revision, null)
    }
    private val exampleDefinitions = mutableSetOf<String>()
    suspend fun activateExample(example: GovernanceExample): PolicyAction = actions.withLock {
        val updated = example.policy(policy, clock.wallMillis())
        val guard = example.guard()
        val additions = listOfNotNull(guard?.definition?.takeIf { it.id !in exampleDefinitions && it.id !in policy.inputGuards && it.id !in policy.outputGuards })
        sdk.updatePolicy(signer.sign(updated), additions)
        additions.forEach { exampleDefinitions.add(it.id) }
        policy = updated
        PolicyAction(updated.revision, null)
    }
    @Volatile private var running: kotlinx.coroutines.Job? = null
    @Volatile var selectedRoute: String = "local"
        private set
    fun selectRoute(route: String) { require(policy.routes.any { it.id == route && it.kind == ProviderKind.LOCAL }); selectedRoute = route }
    fun cancel() { probe.cancelRequested.set(true); if (realDevices) running?.cancel() }
    suspend fun run(scenario: ShowcaseScenario, request: Request = scenario.request): ShowcaseReport = actions.withLock {
        probe.cancelRequested.set(false); probe.lastInput = null
        gate.failStage = when (scenario) {
            ShowcaseScenario.PREFLIGHT_AUDIT_FAILURE -> "preflight"
            ShowcaseScenario.TERMINAL_AUDIT_FAILURE -> "terminal"
            else -> null
        }
        val before = probe.calls.get(); val started = clock.monotonicNanos()
        try {
            running = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
            val effective = if (realDevices && request.routeId == null) request.copy(routeId = selectedRoute, prompt = if (scenario == ShowcaseScenario.OUTPUT_BLOCKED && request.prompt == scenario.request.prompt) "Reply with exactly: demo-restricted-output" else request.prompt) else request
            val result = if (scenario == ShowcaseScenario.CANCELLED) coroutineScope {
                val timer = launch { delay(250); cancel() }
                try { sdk.generate(effective) } finally { timer.cancel() }
            } else sdk.generate(effective)
            ShowcaseReport(result, probe.calls.get() - before, maxOf(0, (clock.monotonicNanos() - started) / 1_000_000),
                if (scenario == ShowcaseScenario.REDACTED) probe.lastInput else null, policy.revision)
        } finally { running = null; gate.failStage = null; probe.cancelRequested.set(false) }
    }
    suspend fun evaluate(request: Request): ShowcaseEvaluation = actions.withLock {
        val before = probe.calls.get()
        ShowcaseEvaluation(sdk.evaluate(if (realDevices && request.routeId == null) request.copy(routeId = selectedRoute) else request), probe.calls.get() - before)
    }
    suspend fun restrictSupport(restrict: Boolean): PolicyAction = actions.withLock {
        val updated = policy.copy(revision = policy.revision + 1, issuedAtMillis = clock.wallMillis() - 1000,
            expiresAtMillis = clock.wallMillis() + 3_600_000, purposes = if (restrict) setOf("assistant") else setOf("assistant", "support"))
        sdk.updatePolicy(signer.sign(updated)); policy = updated
        PolicyAction(updated.revision, null)
    }
    suspend fun testRollback(): PolicyAction = actions.withLock {
        if (policy.revision == initialRevision) {
            val updated = policy.copy(revision = policy.revision + 1)
            sdk.updatePolicy(signer.sign(updated)); policy = updated
        }
        rejectedUpdate(originalBundle)
    }
    private val initialRevision = initialPolicy.revision
    suspend fun testSignature(): PolicyAction = actions.withLock {
        val valid = signer.sign(policy.copy(revision = policy.revision + 1))
        val signature = valid.signature.also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        rejectedUpdate(SignedPolicyBundle(valid.keyId, valid.payload, signature))
    }
    suspend fun testExpiry(): PolicyAction = actions.withLock {
        rejectedUpdate(signer.sign(policy.copy(revision = policy.revision + 1, issuedAtMillis = clock.wallMillis() - 20_000, expiresAtMillis = clock.wallMillis() - 10_000)))
    }
    private suspend fun rejectedUpdate(bundle: SignedPolicyBundle): PolicyAction {
        return try { sdk.updatePolicy(bundle); throw IllegalStateException("Unsafe demonstration update unexpectedly accepted") }
        catch (e: EdgeException) { PolicyAction(policy.revision, e.reason) }
    }
    suspend fun auditRecords(consent: Boolean) = sdk.exportAudit(consent)
    suspend fun clearAudit(consent: Boolean): Int = actions.withLock { audit.pruneBefore(Long.MAX_VALUE, consent) }
    suspend fun close() = sdk.close()
}
object ShowcaseDefinition {
    fun policy(revision: Long, now: Long): Policy = Policy(revision, now - 1000, now + 3_600_000,
        listOf(Route("local", "showcase-local", "scripted-model", ProviderKind.LOCAL), Route("cloud", "unregistered-cloud", "unregistered-model", ProviderKind.CLOUD, "https://example.com/federis-showcase")),
        setOf("assistant", "support"), setOf("public", "internal"), listOf("input-block", "email-redaction"), listOf("output-block"),
        minimumAssurance = Assurance.APP_ASSERTED, allowNetwork = true,
        limits = Limits(maxInputBytes = 1024, maxOutputBytes = 2048, maxOutputTokens = 128, timeoutMs = 1500))
    fun config() = EdgeConfig("local", setOf("local"), setOf("assistant", "support"), setOf("public", "internal"), offline = true,
        limits = Limits(maxInputBytes = 1024, maxOutputBytes = 2048, maxOutputTokens = 128, timeoutMs = 1500))
    fun guards(): Map<String, Guardrail> = mapOf(
        "input-block" to ShowcaseInputGuard(),
        "email-redaction" to LiteralRedactionGuard("email-redaction", mapOf("alice@example.com" to "[redacted email]")),
        "output-block" to LiteralBlockGuard("output-block", listOf("demo-restricted-output")))
    fun contexts() = ContextResolver { TrustedContext(Assurance.APP_ASSERTED, setOf("assistant", "support"), setOf("public", "internal")) }
}
