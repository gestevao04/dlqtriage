package dev.dlqtriage.application.port.input

import dev.dlqtriage.domain.agent.ApprovalQueueItem
import java.util.UUID

interface ReviewActionUseCase {
    fun pendingApprovals(): List<ApprovalQueueItem>

    fun approve(approvalId: UUID): ActionExecutionResult

    fun reject(approvalId: UUID): Boolean
}
