package dev.dlqtriage.application.agent

import dev.dlqtriage.domain.agent.AgentInvestigation

fun interface InvestigationRecorder {
    fun record(investigation: AgentInvestigation)
}

data class InvestigationRuntime(
    val maxSteps: Int = 6,
    val recorder: InvestigationRecorder = InvestigationRecorder {},
) {
    init {
        require(maxSteps > 0)
    }
}
