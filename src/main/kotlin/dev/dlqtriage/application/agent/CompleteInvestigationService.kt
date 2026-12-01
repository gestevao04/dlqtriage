package dev.dlqtriage.application.agent

import dev.dlqtriage.application.port.input.GuardrailDecisionPort
import dev.dlqtriage.application.port.output.AgentRunRepository
import dev.dlqtriage.domain.agent.AgentInvestigation
import org.springframework.stereotype.Service

@Service
class CompleteInvestigationService(
    private val agentRunRepository: AgentRunRepository,
    private val guardrailDecisionPort: GuardrailDecisionPort,
) : InvestigationRecorder {
    override fun record(investigation: AgentInvestigation) {
        agentRunRepository.save(investigation)
        guardrailDecisionPort.apply(investigation)
    }
}
