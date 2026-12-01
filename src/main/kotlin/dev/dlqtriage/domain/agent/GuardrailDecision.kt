package dev.dlqtriage.domain.agent

import dev.dlqtriage.domain.classification.ExpectedAction
import dev.dlqtriage.domain.ingestion.DlqMessageId
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class GuardrailDecision(
    val id: UUID,
    val agentRunId: UUID,
    val messageId: DlqMessageId,
    val action: ExpectedAction,
    val status: GuardrailStatus,
    val estimatedCost: BigDecimal,
    val reason: String,
    val createdAt: Instant,
)

data class ApprovalQueueItem(
    val approvalId: UUID,
    val decisionId: UUID,
    val messageId: DlqMessageId,
    val reason: String,
    val createdAt: Instant,
)

sealed interface ReprocessResult {
    data object Reprocessed : ReprocessResult

    data class Failed(
        val reason: String,
    ) : ReprocessResult
}
