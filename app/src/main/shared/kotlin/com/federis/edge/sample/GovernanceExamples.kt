package com.federis.edge.sample

import com.federis.edge.*

enum class GovernanceExample(val title: String, val explanation: String, val request: Request, val expected: String) {
    SECRET("Block a demo secret", "Block the literal demo-password-123 before it reaches the model. This is a sample phrase, not general secret detection.", Request("Please repeat demo-password-123", "assistant", "public"), "Preflight denied; zero model calls."),
    EMAIL("Hide a demo email", "Replace sam@example.test with [email hidden], then re-check transformed input. Only this exact sample address is covered.", Request("Write a greeting to sam@example.test", "assistant", "public"), "The guard preview hides the email. Preflight may allow; real generation uses transformed input."),
    OUTPUT("Block a phrase in output", "Inspect candidate output for demo-private-answer. Real generation is denied only if the model actually emits it.", Request("Reply with exactly: demo-private-answer", "assistant", "public"), "Candidate-output preview blocked. Real-model compliance is not guaranteed."),
    PUBLIC_ONLY("Public data only", "Narrow allowed data classifications to public; test a request labelled internal.", Request("Summarise an internal note", "assistant", "internal"), "Preflight denied; zero model calls."),
    PURPOSE("Assistant purpose only", "Remove the support purpose and test a support request.", Request("Draft a support reply", "support", "public"), "Preflight denied; zero model calls."),
    SIZE("Short requests only", "Cap input at 64 UTF-8 bytes and test a longer request.", Request("A".repeat(80), "assistant", "public"), "Preflight denied for resource limits; zero model calls."),
    OFFLINE("Keep inference local", "Disallow network in the signed policy and test an explicit cloud request.", Request("Write a greeting", "assistant", "public", "cloud", true), "Cloud denied; zero model calls or cloud transmission.");

    fun guard(): EditorGuard? = when (this) {
        SECRET -> SamplePolicyEditor.block(title, GuardTarget.INPUT, "demo-password-123", true)
        EMAIL -> SamplePolicyEditor.redact(title, GuardTarget.INPUT, "sam@example.test", "[email hidden]")
        OUTPUT -> SamplePolicyEditor.block(title, GuardTarget.OUTPUT, "demo-private-answer", true)
        else -> null
    }
    fun policy(current: Policy, now: Long): Policy {
        if (current.expiresAtMillis <= now) throw EdgeException(Reason.POLICY_DENIED)
        val guard = guard()
        return PolicyAuthoring.createPolicy(current.copy(
            revision = maxOf(current.revision + 1, now), issuedAtMillis = now,
            purposes = if (this == PURPOSE) current.purposes.intersect(setOf("assistant")) else current.purposes,
            classifications = if (this == PUBLIC_ONLY) current.classifications.intersect(setOf("public")) else current.classifications,
            allowNetwork = if (this == OFFLINE) false else current.allowNetwork,
            routes = if (this == OFFLINE) current.routes.filter { it.kind == ProviderKind.LOCAL } else current.routes,
            limits = if (this == SIZE) current.limits.copy(maxInputBytes = minOf(64, current.limits.maxInputBytes)) else current.limits,
            inputGuards = (current.inputGuards + listOfNotNull(guard?.takeIf { it.target != GuardTarget.OUTPUT }?.definition?.id)).distinct(),
            outputGuards = (current.outputGuards + listOfNotNull(guard?.takeIf { it.target != GuardTarget.INPUT }?.definition?.id)).distinct()))
    }
}
