package dev.dlqtriage.application.action

import dev.dlqtriage.application.port.input.ActionExecutionResult
import dev.dlqtriage.application.port.input.ExecuteActionUseCase
import dev.dlqtriage.application.port.input.ReviewActionUseCase
import dev.dlqtriage.application.port.output.ApprovalRepository
import dev.dlqtriage.domain.agent.ApprovalQueueItem
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class ReviewActionService(
    private val approvalRepository: ApprovalRepository,
    private val executeActionUseCase: ExecuteActionUseCase,
) : ReviewActionUseCase {
    override fun pendingApprovals(): List<ApprovalQueueItem> = approvalRepository.findPending()

    override fun approve(approvalId: UUID): ActionExecutionResult {
        val decision = approvalRepository.approve(approvalId) ?: return ActionExecutionResult.NotExecutable
        return executeActionUseCase.execute(decision.id)
    }

    override fun reject(approvalId: UUID): Boolean = approvalRepository.reject(approvalId)
}
