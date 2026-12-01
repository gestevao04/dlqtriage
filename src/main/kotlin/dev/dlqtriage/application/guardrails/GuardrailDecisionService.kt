package dev.dlqtriage.application.guardrails

import dev.dlqtriage.application.port.input.ActionExecutionResult
import dev.dlqtriage.application.port.input.ExecuteActionUseCase
import dev.dlqtriage.application.port.input.GuardrailDecisionPort
import dev.dlqtriage.application.port.output.DecisionRepository
import dev.dlqtriage.domain.agent.AgentInvestigation
import dev.dlqtriage.domain.agent.GuardrailDecision
import dev.dlqtriage.domain.agent.GuardrailPolicy
import dev.dlqtriage.domain.agent.GuardrailStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.util.UUID

@Service
class GuardrailDecisionService(
    private val policy: GuardrailPolicy,
    private val decisionRepository: DecisionRepository,
    private val executeActionUseCase: ExecuteActionUseCase,
    private val clock: Clock,
) : GuardrailDecisionPort {
    override fun apply(investigation: AgentInvestigation) {
        val evaluation = policy.evaluate(investigation)
        val decision =
            GuardrailDecision(
                id = UUID.randomUUID(),
                agentRunId = investigation.run.id,
                messageId = investigation.run.messageId,
                action = evaluation.action,
                status = evaluation.status,
                estimatedCost = evaluation.estimatedCost,
                reason = evaluation.reason,
                createdAt = clock.instant(),
            )
        decisionRepository.save(
            decision = decision,
            createApproval = evaluation.status == GuardrailStatus.AWAITING_APPROVAL,
        )
        if (evaluation.status == GuardrailStatus.REPROCESSING) {
            when (val result = executeActionUseCase.execute(decision.id)) {
                ActionExecutionResult.Completed -> Unit
                is ActionExecutionResult.Failed ->
                    logger.error("Automatic reprocessing failed for decision {}: {}", decision.id, result.reason)
                ActionExecutionResult.NotExecutable ->
                    logger.error("Automatic reprocessing was not executable for decision {}", decision.id)
            }
        }
    }

    private companion object {
        val logger = LoggerFactory.getLogger(GuardrailDecisionService::class.java)
    }
}
