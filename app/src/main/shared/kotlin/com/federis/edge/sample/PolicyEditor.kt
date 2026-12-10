package com.federis.edge.sample

import com.federis.edge.*

enum class GuardTarget { INPUT, OUTPUT, BOTH }
data class EditorGuard(val label: String, val target: GuardTarget, val definition: GuardrailDefinition)
data class PolicyEditorDraft(
    val purposes: Set<String>, val classifications: Set<String>, val routeIds: Set<String>,
    val maxInputBytes: Int, val maxOutputBytes: Int, val maxOutputTokens: Int,
    val timeoutMs: Long, val lifetimeMinutes: Int, val minBatteryPercent: Int
) {
    companion object {
        fun from(policy: Policy) = PolicyEditorDraft(policy.purposes, policy.classifications,
            policy.routes.filter { it.kind == ProviderKind.LOCAL }.map { it.id }.toSet(), policy.limits.maxInputBytes,
            policy.limits.maxOutputBytes, policy.limits.maxOutputTokens, policy.limits.timeoutMs, 60, policy.limits.minBatteryPercent)
    }
}
object SamplePolicyEditor {
    fun block(label: String, target: GuardTarget, text: String, ignoreCase: Boolean): EditorGuard {
        validateLabel(label)
        val terms = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        return EditorGuard(label.trim(), target, GuardrailAuthoring.block(terms, ignoreCase))
    }
    fun redact(label: String, target: GuardTarget, source: String, replacement: String): EditorGuard {
        validateLabel(label)
        return EditorGuard(label.trim(), target, GuardrailAuthoring.redact(mapOf(source to replacement)))
    }
    private fun validateLabel(label: String) {
        if (label.isBlank() || label.length > 60) throw EdgeException(Reason.CONFIG_INVALID)
    }
    fun createPolicy(base: Policy, mandatoryInput: List<String>, mandatoryOutput: List<String>,
                     draft: PolicyEditorDraft, rules: List<EditorGuard>, now: Long): Policy {
        if (rules.size > 16 || rules.map { it.definition.id }.distinct().size != rules.size ||
            draft.lifetimeMinutes !in 1..1440 || draft.routeIds.isEmpty() ||
            !setOf("assistant", "support").containsAll(draft.purposes) || !setOf("public", "internal").containsAll(draft.classifications)) {
            throw EdgeException(Reason.CONFIG_INVALID)
        }
        val local = base.routes.filter { it.kind == ProviderKind.LOCAL }
        if (!local.map { it.id }.containsAll(draft.routeIds)) throw EdgeException(Reason.CONFIG_INVALID)
        val revision = maxOf(base.revision + 1, now)
        return PolicyAuthoring.createPolicy(base.copy(revision = revision, issuedAtMillis = now,
            expiresAtMillis = now + draft.lifetimeMinutes * 60_000L, routes = local.filter { it.id in draft.routeIds },
            purposes = draft.purposes.toSet(), classifications = draft.classifications.toSet(), allowNetwork = false,
            inputGuards = (mandatoryInput + rules.filter { it.target != GuardTarget.OUTPUT }.map { it.definition.id }).distinct(),
            outputGuards = (mandatoryOutput + rules.filter { it.target != GuardTarget.INPUT }.map { it.definition.id }).distinct(),
            limits = base.limits.copy(maxInputBytes = draft.maxInputBytes, maxOutputBytes = draft.maxOutputBytes,
                maxOutputTokens = draft.maxOutputTokens, timeoutMs = draft.timeoutMs, minBatteryPercent = draft.minBatteryPercent)))
    }
}
