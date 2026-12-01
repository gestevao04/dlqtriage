package dev.dlqtriage.application.port.input

import dev.dlqtriage.domain.agent.AgentInvestigation

fun interface GuardrailDecisionPort {
    fun apply(investigation: AgentInvestigation)
}
