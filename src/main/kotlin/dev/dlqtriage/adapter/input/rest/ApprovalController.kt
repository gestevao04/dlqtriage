package dev.dlqtriage.adapter.input.rest

import dev.dlqtriage.application.port.input.ActionExecutionResult
import dev.dlqtriage.application.port.input.ReviewActionUseCase
import dev.dlqtriage.domain.agent.ApprovalQueueItem
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.util.UUID

@RestController
@RequestMapping("/api/approvals")
class ApprovalController(
    private val reviewActionUseCase: ReviewActionUseCase,
) {
    @GetMapping
    fun pendingApprovals(): List<ApprovalResponse> =
        reviewActionUseCase
            .pendingApprovals()
            .map(ApprovalQueueItem::toResponse)

    @PostMapping("/{approvalId}/approve")
    fun approve(
        @PathVariable approvalId: UUID,
    ): ResponseEntity<ActionResponse> =
        when (val result = reviewActionUseCase.approve(approvalId)) {
            ActionExecutionResult.Completed -> ResponseEntity.ok(ActionResponse("REPROCESSED"))
            is ActionExecutionResult.Failed ->
                ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(ActionResponse("FAILED", result.reason))
            ActionExecutionResult.NotExecutable ->
                ResponseEntity.status(HttpStatus.CONFLICT).body(ActionResponse("NOT_EXECUTABLE"))
        }

    @PostMapping("/{approvalId}/reject")
    fun reject(
        @PathVariable approvalId: UUID,
    ): ResponseEntity<ActionResponse> =
        if (reviewActionUseCase.reject(approvalId)) {
            ResponseEntity.ok(ActionResponse("REJECTED"))
        } else {
            ResponseEntity.status(HttpStatus.CONFLICT).body(ActionResponse("NOT_PENDING"))
        }
}

data class ApprovalResponse(
    val approvalId: UUID,
    val decisionId: UUID,
    val messageId: UUID,
    val reason: String,
    val createdAt: Instant,
)

data class ActionResponse(
    val status: String,
    val reason: String? = null,
)

private fun ApprovalQueueItem.toResponse() =
    ApprovalResponse(
        approvalId = approvalId,
        decisionId = decisionId,
        messageId = messageId.value,
        reason = reason,
        createdAt = createdAt,
    )
