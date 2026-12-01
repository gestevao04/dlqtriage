package dev.dlqtriage.application.port.output

import dev.dlqtriage.domain.agent.GuardrailDecision
import dev.dlqtriage.domain.agent.GuardrailStatus
import java.util.UUID

interface DecisionRepository {
    fun save(
        decision: GuardrailDecision,
        createApproval: Boolean,
    )

    fun findById(id: UUID): GuardrailDecision?

    fun claimForExecution(id: UUID): GuardrailDecision?

    fun updateStatus(
        id: UUID,
        status: GuardrailStatus,
        reason: String,
    ): Boolean
}
