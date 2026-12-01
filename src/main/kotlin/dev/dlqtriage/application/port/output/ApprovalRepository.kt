package dev.dlqtriage.application.port.output

import dev.dlqtriage.domain.agent.ApprovalQueueItem
import dev.dlqtriage.domain.agent.GuardrailDecision
import java.util.UUID

interface ApprovalRepository {
    fun findPending(): List<ApprovalQueueItem>

    fun approve(approvalId: UUID): GuardrailDecision?

    fun reject(approvalId: UUID): Boolean
}
