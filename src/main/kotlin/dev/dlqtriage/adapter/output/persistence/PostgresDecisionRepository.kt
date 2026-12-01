package dev.dlqtriage.adapter.output.persistence

import dev.dlqtriage.application.port.output.DecisionRepository
import dev.dlqtriage.domain.agent.GuardrailDecision
import dev.dlqtriage.domain.agent.GuardrailStatus
import dev.dlqtriage.domain.classification.ExpectedAction
import dev.dlqtriage.domain.ingestion.DlqMessageId
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID

@Repository
class PostgresDecisionRepository(
    private val jdbcTemplate: JdbcTemplate,
) : DecisionRepository {
    @Transactional
    override fun save(
        decision: GuardrailDecision,
        createApproval: Boolean,
    ) {
        jdbcTemplate.update(
            """
            INSERT INTO decision (
                id, agent_run_id, message_id, action, status, estimated_cost, reason, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            decision.id,
            decision.agentRunId,
            decision.messageId.value,
            decision.action.name,
            decision.status.name,
            decision.estimatedCost,
            decision.reason,
            Timestamp.from(decision.createdAt),
        )
        if (createApproval) {
            jdbcTemplate.update(
                "INSERT INTO approval (id, decision_id, status, created_at) VALUES (?, ?, 'PENDING', ?)",
                UUID.randomUUID(),
                decision.id,
                Timestamp.from(decision.createdAt),
            )
        }
    }

    override fun findById(id: UUID): GuardrailDecision? =
        jdbcTemplate
            .query(
                "SELECT * FROM decision WHERE id = ?",
                ::mapGuardrailDecision,
                id,
            ).firstOrNull()

    override fun claimForExecution(id: UUID): GuardrailDecision? {
        val claimed =
            jdbcTemplate.update(
                """
                UPDATE decision
                SET status = 'EXECUTING'
                WHERE id = ? AND action = 'REPROCESS' AND status = 'REPROCESSING'
                """.trimIndent(),
                id,
            )
        return if (claimed == 1) findById(id) else null
    }

    override fun updateStatus(
        id: UUID,
        status: GuardrailStatus,
        reason: String,
    ): Boolean =
        jdbcTemplate.update(
            "UPDATE decision SET status = ?, reason = ? WHERE id = ? AND status = 'EXECUTING'",
            status.name,
            reason,
            id,
        ) == 1
}

internal fun mapGuardrailDecision(
    resultSet: ResultSet,
    @Suppress("UNUSED_PARAMETER")
    rowNumber: Int,
) = GuardrailDecision(
    id = resultSet.getObject("id", UUID::class.java),
    agentRunId = resultSet.getObject("agent_run_id", UUID::class.java),
    messageId = DlqMessageId(resultSet.getObject("message_id", UUID::class.java)),
    action = ExpectedAction.valueOf(resultSet.getString("action")),
    status = GuardrailStatus.valueOf(resultSet.getString("status")),
    estimatedCost = resultSet.getBigDecimal("estimated_cost"),
    reason = resultSet.getString("reason"),
    createdAt = resultSet.getTimestamp("created_at").toInstant(),
)
