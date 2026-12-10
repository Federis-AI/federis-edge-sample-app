package com.federis.edge.sample.checks

import com.federis.edge.*
import com.federis.edge.sample.*
import com.federis.edge.catalog.*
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
    val base = ShowcaseDefinition.policy(1, System.currentTimeMillis())
    // Caption-format fixtures test approved output, not wall-clock timeout. Keep
    // the real demo policy and dedicated timeout/cancellation tests unchanged.
    val p = if (captionOutput == null) base else base.copy(limits = base.limits.copy(timeoutMs = 10_000))
    val bundle = signer.sign(p)
    val gate = ShowcaseAuditGate(f.audit)
    val provider = HostLocalProvider("showcase-local", "scripted-model", if (captionOutput == null) ScriptedShowcaseRuntime(probe) else LocalRuntime { input, _, output ->
        probe.calls.incrementAndGet(); probe.lastInput = input; output.append(captionOutput); 1
    })
    val baseConfig = ShowcaseDefinition.config()
    val config = if (captionOutput == null) baseConfig else baseConfig.copy(limits = baseConfig.limits.copy(timeoutMs = 10_000))
    val sdk = FederisEdge.initialize(config, bundle, f.verifier(), mapOf("showcase-local" to provider), ShowcaseDefinition.guards(),
        ShowcaseDefinition.contexts(), ResourceProbe { ResourceState(Long.MAX_VALUE, 100) }, gate)
    return ShowcaseController(sdk, p, bundle, signer, f.audit, gate, probe) to probe
}
private var passed = 0
private suspend fun test(name: String, action: suspend (Fixture) -> Unit) {
    val fixture = Fixture()
    try { action(fixture); passed++; println("PASS $name") } finally { fixture.directory.deleteRecursively() }
}
fun main(args: Array<String>) = runBlocking {
    if ("--probeCatalog" in args) {
        val hub = HuggingFaceCatalog()
        val page = hub.listModels(CatalogQuery(search = "gemma", runtimeOnly = true, limit = 8), true)
        val result = CatalogPresentation.resolvePage(page.models, { hub.resolveModel(it.id, true, it.revision) },
            { artifact -> ModelAssessment(artifact, Accelerator.CPU, FitStatus.UNKNOWN, null, listOf("Host metadata probe; no phone assessment"), setOf(Modality.TEXT)) })
        check(result.entries.isNotEmpty() && result.entries.any { entry -> entry.assessments.any { it.artifact.filename.endsWith(".litertlm") } })
        val gemma = result.entries.first { it.model.id == "litert-community/gemma-4-E2B-it-litert-lm" }
        check(ModelCapability.TEXT_GENERATION in gemma.model.capabilities && Modality.TEXT in gemma.model.modalities)
        check(gemma.assessments.any { it.artifact.filename == "gemma-4-E2B-it.litertlm" })
        println("PASS live SDK catalog: ${result.entries.size} repositories retained; ${result.errors.size} per-repository metadata failures; no weights downloaded")
        for (entry in result.entries) println("${entry.model.id}: ${entry.assessments.size} pinned artifacts")
        return@runBlocking
    }
    test("Enterprise real inputs produce scoped requests without synthetic facts") { _ ->
        for (choice in EnterpriseUseCase.entries) {
            val input = EnterpriseInput(choice, "Travel lodging receipt limit is INR 2000.", if (choice == EnterpriseUseCase.SERVICE) "What is the lodging limit?" else "")
            val prepared = EnterpriseWorkflows.prepare(input)
            check(prepared.request.classification == "internal" && !prepared.request.authorizeCloud)
            check(prepared.request.prompt.contains(input.source) && !prepared.request.prompt.contains("Acme Demo"))
            check(prepared.request.prompt.toByteArray().size <= 2048 && prepared.excerpts.single().id == 1)
        }
        check(runCatching { EnterpriseWorkflows.prepare(EnterpriseInput(EnterpriseUseCase.SALES, "x".repeat(1201))) }.isFailure)
        check(runCatching { EnterpriseWorkflows.prepare(EnterpriseInput(EnterpriseUseCase.SALES, "")) }.isFailure)
    }
    test("Enterprise policy retrieval is bounded and refuses unmatched questions") { _ ->
        val source = "Lodging allowance is INR 2000.\n" + "Unrelated policy text.\n".repeat(400)
        val prepared = EnterpriseWorkflows.prepare(EnterpriseInput(EnterpriseUseCase.SERVICE, source, "Lodging allowance?"))
        check(prepared.excerpts.size <= 8 && prepared.excerpts.all { it.text.contains("Lodging") })
        check(prepared.request.prompt.toByteArray().size <= 2048)
        for (input in listOf(EnterpriseInput(EnterpriseUseCase.SERVICE, source, "UnknownTopic?"), EnterpriseInput(EnterpriseUseCase.SERVICE, source), EnterpriseInput(EnterpriseUseCase.SERVICE, "x".repeat(32001), "x"), EnterpriseInput(EnterpriseUseCase.SALES, "abc\u0000def"))) check(runCatching { EnterpriseWorkflows.prepare(input) }.isFailure)
    }
    test("Enterprise structured output rejects missing duplicate and invented references") { _ ->
        val prepared = EnterpriseWorkflows.prepare(EnterpriseInput(EnterpriseUseCase.SALES, "Customer requested a quotation."))
        val good = "REPORT|1|Quotation requested.\nNEXT|1|Prepare quotation.\nDRAFT|1|Thank you for your request."
        check(EnterpriseWorkflows.parse(prepared, good)!!.sections.size == 3)
        check(EnterpriseWorkflows.parse(prepared, "```text\n" + good.replace("|1|", "|[1]|") + "\n```") != null)
        for (bad in listOf(good.replace("NEXT|1", "NEXT|99"), good.replace("NEXT|1", "REPORT|1"), good.substringBefore("DRAFT"), good + "\nExtra commentary", good.replace("REPORT|1", "REPORT|1,1"), "x".repeat(8001))) check(EnterpriseWorkflows.parse(prepared, bad) == null)
    }
    test("Enterprise input changes cancellations and edits invalidate late results and exports") { _ ->
        val session = EnterpriseSession(); session.update(EnterpriseInput(EnterpriseUseCase.SALES, "Customer requested a quotation."))
        val (first, prepared) = session.begin()
        session.update(session.input.copy(source = "Changed notes."))
        val text = "REPORT|1|A report.\nNEXT|1|An action.\nDRAFT|1|A draft."
        check(!session.finish(first, prepared, Completion.Approved(java.util.UUID.randomUUID(), text, 1L, "test", "test")))
        val (second, next) = session.begin(); session.fail(second, "Cancelled")
        check(!session.finish(second, next, Completion.Approved(java.util.UUID.randomUUID(), text, 1L, "test", "test")))
    }
    test("Enterprise actual SDK output denial never creates a report") { f ->
        val (controller, probe) = showcase(f, "demo-restricted-output")
        val session = EnterpriseSession(); session.update(EnterpriseInput(EnterpriseUseCase.SALES, "Customer requested a quotation."))
        val (ticket, prepared) = session.begin()
        val completion = controller.run(ShowcaseScenario.APPROVED, prepared.request).completion
        check(completion is Completion.Denied && probe.calls.get() == 1)
        check(session.finish(ticket, prepared, completion) && session.document == null && runCatching { session.export() }.isFailure)
        controller.close()
    }
    test("Enterprise input and audit failures fail closed without report fallback") { f ->
        val (controller, probe) = showcase(f, "REPORT|1|A report.\nNEXT|1|An action.\nDRAFT|1|A draft.")
        for ((scenario, expected) in listOf(ShowcaseScenario.PREFLIGHT_AUDIT_FAILURE to 0, ShowcaseScenario.TERMINAL_AUDIT_FAILURE to 1)) {
            val session = EnterpriseSession(); session.update(EnterpriseInput(EnterpriseUseCase.SALES, "Customer requested a quotation."))
            val (ticket, prepared) = session.begin(); val before = probe.calls.get()
            val completion = controller.run(scenario, prepared.request).completion
            check(completion is Completion.Denied && probe.calls.get() - before == expected)
            session.finish(ticket, prepared, completion); check(session.document == null)
        }
        val prepared = EnterpriseWorkflows.prepare(EnterpriseInput(EnterpriseUseCase.SALES, "demo-block-input"))
        val before = probe.calls.get()
        check(controller.run(ShowcaseScenario.APPROVED, prepared.request).completion is Completion.Denied && probe.calls.get() == before)
        controller.close()
    }
    test("Enterprise approved model reports export real reviewed content and reject stale snapshots") { f ->
        val (controller, _) = showcase(f, "REPORT|1|Quotation requested.\nNEXT|1|Prepare quotation.\nDRAFT|1|Thank you for your request.")
        val session = EnterpriseSession(); session.update(EnterpriseInput(EnterpriseUseCase.SALES, "Customer requested a quotation."))
        val (ticket, prepared) = session.begin()
        check(session.finish(ticket, prepared, controller.run(ShowcaseScenario.APPROVED, prepared.request).completion))
        val snapshot = session.export(); check(session.matches(snapshot.first, snapshot.second))
        check(snapshot.second.contains("Customer requested a quotation.") && snapshot.second.contains("Thank you for your request."))
        session.edit(2, "I will prepare the requested quotation.")
        check(!session.matches(snapshot.first, snapshot.second) && session.export().second.contains("Includes employee edits"))
        session.clear(); check(session.document == null && session.input.source.isEmpty() && !session.matches(snapshot.first, snapshot.second))
        controller.close()
    }
    test("Manual SMS import validates user dates and bounded input") { _ ->
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        val date = java.time.LocalDate.now(zone).minusDays(1)
        val messages = ManualSmsImport.messages("INR 125.50 spent on HDFC credit card xx1234\n\nOTP 123456 for INR 50", date.toString(), "MANUAL", zone, "batch")
        check(messages.size == 2 && messages.map { it.id }.distinct().size == 2)
        check(java.time.Instant.ofEpochMilli(messages.first().receivedMillis).atZone(zone).toLocalDate() == date)
        check(SmsTransactionParser.scan(messages).transactions.single().amount.toPlainString() == "125.50")
        for ((text, day, sender) in listOf(Triple("", date.toString(), "MANUAL"), Triple("x".repeat(40001), date.toString(), "MANUAL"), Triple("x", date.plusDays(2).toString(), "MANUAL"), Triple("x", "2026-02-30", "MANUAL"), Triple("x", date.toString(), "bad sender"), Triple(List(101) { "x" }.joinToString("\n"), date.toString(), "MANUAL"))) {
            check(runCatching { ManualSmsImport.messages(text, day, sender, zone, "batch") }.isFailure)
        }
    }
    test("SMS extraction separates transactions from OTP bills offers and balances") { _ ->
        val now = java.time.Instant.parse("2026-10-24T06:30:00Z").toEpochMilli()
        fun sms(id: String, body: String) = SmsEnvelope(id, "DEMO-HDFC", body, now)
        val debit = SmsTransactionParser.parse(sms("one", "INR 1,250.50 spent on HDFC credit card xx1234 at CAFE on 24-Oct. Available limit INR 90,000.00. Ref ABC123456"))!!
        check(debit.amount.toPlainString() == "1250.50" && debit.lastFour == "1234" && debit.kind == MoneyInstrument.CREDIT_CARD && debit.direction == MoneyDirection.DEBIT)
        val credit = SmsTransactionParser.parse(sms("two", "HDFC A/c XX5678 credited INR 25,000.00 from salary. Avl balance INR 30,000.00"))!!
        check(credit.amount.toPlainString() == "25000.00" && credit.kind == MoneyInstrument.ACCOUNT && credit.direction == MoneyDirection.CREDIT)
        for (body in listOf("OTP 123456 for INR 100 spent on credit card xx1234", "INR 500 payment due on card xx1234", "Payment INR 500 failed for card xx1234", "Offer INR 100 credited cashback on card xx1234", "Available balance INR 500 in account xx1234", "INR 1,2,3 debited account xx1234", "INR 100 and INR 200 spent on credit card xx1234", "USD 10 spent on credit card xx1234 INR 850")) check(SmsTransactionParser.parse(sms("bad", body)) == null)
        check(SmsTransactionParser.parse(SmsEnvelope("unknown", "UNKNOWN", "Rs 100 debited from account xx1234", now)) == null)
        check(SmsTransactionParser.parse(SmsEnvelope("alias", "VM-HDFCBK", "Rs 100 debited from account xx1234", now))!!.bank == "HDFC")
        val ambiguous = sms("three", "INR 500 debited from account xx5678 to credit card xx1234")
        val result = SmsTransactionParser.scan(listOf(sms("one", debit.source), sms("copy", debit.source), ambiguous))
        check(result.transactions.size == 1 && result.review.size == 1)
    }
    test("SMS monthly questions use exact decimal math and instrument boundaries") { _ ->
        val zone = java.time.ZoneId.of("Asia/Kolkata"); val today = java.time.LocalDate.of(2026, 10, 24)
        fun row(id: String, body: String, instant: String) = SmsTransactionParser.parse(SmsEnvelope(id, "DEMO-HDFC", body, java.time.Instant.parse(instant).toEpochMilli()))!!
        val rows = listOf(row("a", "INR 0.10 spent on HDFC credit card xx1234", "2026-10-01T00:00:00Z"),
            row("b", "INR 0.20 spent on HDFC credit card xx1234", "2026-10-02T00:00:00Z"),
            row("c", "INR 100 spent on HDFC debit card xx1234", "2026-10-02T00:00:00Z"),
            row("d", "INR 999 spent on HDFC credit card xx1234", "2026-09-30T18:29:59Z"),
            row("e", "INR 5 spent on HDFC credit card xx1234", "2026-09-30T18:30:00Z"),
            row("f", "HDFC account xx5678 credited INR 1000.25", "2026-10-10T00:00:00Z"))
        val q = TransactionQuestions.parse("How much did I spend on HDFC credit card 1234 this month?", today)!!
        check(TransactionQuestions.answer(q, rows, zone).total.toPlainString() == "5.30")
        val c = TransactionQuestions.parse("How much credit did I receive in bank account 5678 this month?", today)!!
        check(TransactionQuestions.answer(c, rows, zone).total.toPlainString() == "1000.25")
        val last = TransactionQuestions.parse("spending on credit card 1234 last month", today)!!
        check(TransactionQuestions.answer(last, rows, zone).total.toPlainString() == "999.00")
        check(TransactionQuestions.parse("spend on credit card 2026 in 2026-10", today)!!.suffix == "2026")
        check(TransactionQuestions.parse("What is my account balance this month?", today) == null)
        check(TransactionQuestions.parse("spending excluding groceries this month", today) == null)
    }
    test("SMS model interpretation validates plans and never contains transaction records") { f ->
        val today = java.time.LocalDate.of(2026, 10, 24)
        val question = "Spending on HDFC credit card 1234 this month"
        val plan = TransactionQuestions.parsePlan("TOTAL|DEBIT|CREDIT_CARD|1234|2026-10|HDFC", question, today)!!
        check(plan.suffix == "1234")
        check(TransactionQuestions.parsePlan("TOTAL|DEBIT|CARD|9999|2026-10|HDFC", question, today) == null)
        check(TransactionQuestions.parsePlan("TOTAL|DEBIT|CARD|1234|2027-10|HDFC", question, today) == null)
        check(TransactionQuestions.parsePlan("TOTAL|CREDIT|ALL|ALL|2026-10|ALL", "credits this month", today) != null)
        val request = TransactionQuestions.planRequest(question, today)
        check(request.classification == "internal" && request.routeId == null)
        val (controller, probe) = showcase(f, "TOTAL|DEBIT|CREDIT_CARD|1234|2026-10|HDFC")
        check(controller.run(ShowcaseScenario.APPROVED, request).completion is Completion.Approved)
        check(probe.lastInput!!.contains(question) && !probe.lastInput!!.contains("CAFE"))
        denied(controller.run(ShowcaseScenario.APPROVED, TransactionQuestions.planRequest("demo-block-input", today)).completion, Reason.GUARD_BLOCKED)
        check(probe.calls.get() == 1)
        controller.close()
    }
    test("catalog retains non-fit results and ranks estimated-fit small models first") { _ ->
        fun entry(name: String, status: FitStatus, size: Long): DeviceModelEntry {
            val model = HubModel("publisher/$name", "a".repeat(40), "apache-2.0", false, "text-generation", emptySet(), setOf(Modality.TEXT), setOf(ModelCapability.TEXT_GENERATION), listOf("model.litertlm"), 100, 10, emptyList())
            val artifact = ModelArtifact(model.id, model.revision!!, "model.litertlm", size, "b".repeat(64), model.license, false, model.modalities, model.capabilities)
            return DeviceModelEntry(model, listOf(ModelAssessment(artifact, Accelerator.CPU, status, size, emptyList(), setOf(Modality.TEXT))))
        }
        val input = listOf(entry("big", FitStatus.NEEDS_MEMORY, 400), entry("unsupported", FitStatus.UNSUPPORTED, 10), entry("large-fit", FitStatus.CANDIDATE, 200), entry("small-fit", FitStatus.CANDIDATE, 100))
        val ranked = CatalogPresentation.rank(input)
        check(ranked.size == input.size && ranked.map { it.model.id }.toSet() == input.map { it.model.id }.toSet())
        check(ranked.first().model.id == "publisher/small-fit")
        check(CatalogPresentation.summary(input.first().assessments).startsWith("More free memory needed"))
    }
    test("catalog one repository failure preserves other verified artifacts") { _ ->
        fun model(name: String) = HubModel("publisher/$name", "a".repeat(40), "apache-2.0", false, "text-generation", emptySet(), setOf(Modality.TEXT), setOf(ModelCapability.TEXT_GENERATION), listOf("model.litertlm"), 100, 10, emptyList())
        val good = model("good"); val bad = model("bad")
        val result = CatalogPresentation.resolvePage(listOf(bad, good), { value ->
            if (value == bad) throw CatalogException(CatalogReason.METADATA_INVALID)
            ResolvedModel(value, listOf(ModelArtifact(value.id, value.revision!!, "model.litertlm", 100, "b".repeat(64), value.license, false, value.modalities, value.capabilities)))
        }, { artifact -> ModelAssessment(artifact, Accelerator.CPU, FitStatus.NEEDS_MEMORY, 200, emptyList(), setOf(Modality.TEXT)) })
        check(result.entries.size == 2 && result.entries.first().model == good)
        check(result.errors[bad.id] == CatalogReason.METADATA_INVALID)
        check(result.entries.single { it.model == bad }.assessments.isEmpty())
        try {
            CatalogPresentation.resolvePage(listOf(good), { throw CancellationException() }, { error("Must not assess") })
            error("Cancellation swallowed")
        } catch (_: CancellationException) { }
    }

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
        check(result == MemeResult.Ready(MemeCaptions("Just one quick meeting", "Three coffees later"))) { "Unexpected caption result: ${result::class.simpleName} ${(result as? MemeResult.Denied)?.reason.orEmpty()}" }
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
