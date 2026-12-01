package dev.dlqtriage.application.action

import dev.dlqtriage.application.port.input.ActionExecutionResult
import dev.dlqtriage.application.port.input.ExecuteActionUseCase
import dev.dlqtriage.application.port.output.DecisionRepository
import dev.dlqtriage.application.port.output.MessageLookupPort
import dev.dlqtriage.application.port.output.ReprocessPort
import dev.dlqtriage.domain.agent.GuardrailStatus
import dev.dlqtriage.domain.agent.ReprocessResult
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ExecuteActionService(
    private val decisionRepository: DecisionRepository,
    private val messageLookupPort: MessageLookupPort,
    private val reprocessPort: ReprocessPort,
) : ExecuteActionUseCase {
    override fun execute(decisionId: UUID): ActionExecutionResult {
        val decision =
            decisionRepository.claimForExecution(decisionId)
                ?: return ActionExecutionResult.NotExecutable
        val message = messageLookupPort.findById(decision.messageId)

        return if (message == null) {
            val updated =
                decisionRepository.updateStatus(
                    decisionId,
                    GuardrailStatus.FAILED,
                    "Message no longer exists.",
                )
            if (updated) {
                ActionExecutionResult.Failed("Message no longer exists.")
            } else {
                ActionExecutionResult.Failed("Unable to record the missing-message failure.")
            }
        } else {
            when (val result = reprocessPort.reprocess(message, decision.id)) {
                ReprocessResult.Reprocessed -> {
                    val updated =
                        decisionRepository.updateStatus(
                            decisionId,
                            GuardrailStatus.REPROCESSED,
                            "Message was published for reprocessing.",
                        )
                    if (updated) {
                        ActionExecutionResult.Completed
                    } else {
                        ActionExecutionResult.Failed("Reprocessing completed, but its result could not be recorded.")
                    }
                }
                is ReprocessResult.Failed -> {
                    val updated = decisionRepository.updateStatus(decisionId, GuardrailStatus.FAILED, result.reason)
                    if (updated) {
                        ActionExecutionResult.Failed(result.reason)
                    } else {
                        ActionExecutionResult.Failed("Reprocessing failed and the failure could not be recorded.")
                    }
                }
            }
        }
    }
}
