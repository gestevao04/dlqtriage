package dev.dlqtriage.adapter.output.persistence

import dev.dlqtriage.application.port.output.ApprovalRepository
import dev.dlqtriage.domain.agent.ApprovalQueueItem
import dev.dlqtriage.domain.agent.GuardrailDecision
import dev.dlqtriage.domain.ingestion.DlqMessageId
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.sql.ResultSet
import java.util.UUID

@Repository
class PostgresApprovalRepository(
    private val jdbcTemplate: JdbcTemplate,
) : ApprovalRepository {
    override fun findPending(): List<ApprovalQueueItem> =
        jdbcTemplate.query(
            """
            SELECT a.id AS approval_id, d.id AS decision_id, d.message_id, d.reason, d.created_at
            FROM approval a
            JOIN decision d ON d.id = a.decision_id
            WHERE a.status = 'PENDING'
            ORDER BY a.created_at, a.id
            """.trimIndent(),
            ::mapQueueItem,
        )

    @Transactional
    override fun approve(approvalId: UUID): GuardrailDecision? {
        val updated =
            jdbcTemplate.update(
                """
                UPDATE approval
                SET status = 'APPROVED', reviewed_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'PENDING'
                """.trimIndent(),
                approvalId,
            )
        if (updated != 1) return null

        val decisionId =
            jdbcTemplate.queryForObject(
                "SELECT decision_id FROM approval WHERE id = ?",
                UUID::class.java,
                approvalId,
            ) ?: error("Approved action is missing its decision.")
        val decisionUpdated =
            jdbcTemplate.update(
                """
                UPDATE decision SET status = 'REPROCESSING'
                WHERE id = ? AND action = 'REPROCESS' AND status = 'AWAITING_APPROVAL'
                """.trimIndent(),
                decisionId,
            )
        check(decisionUpdated == 1) { "Approval is not linked to an actionable decision." }
        return findDecision(decisionId) ?: error("Approved decision disappeared.")
    }

    @Transactional
    override fun reject(approvalId: UUID): Boolean {
        val updated =
            jdbcTemplate.update(
                """
                UPDATE approval
                SET status = 'REJECTED', reviewed_at = CURRENT_TIMESTAMP
                WHERE id = ? AND status = 'PENDING'
                """.trimIndent(),
                approvalId,
            )
        if (updated != 1) return false
        val decisionUpdated =
            jdbcTemplate.update(
                """
                UPDATE decision
                SET status = 'ESCALATED', reason = 'Reprocessing was rejected by a human reviewer.'
                WHERE id = (SELECT decision_id FROM approval WHERE id = ?)
                  AND status = 'AWAITING_APPROVAL'
                """.trimIndent(),
                approvalId,
            )
        check(decisionUpdated == 1) { "Approval is not linked to a decision awaiting review." }
        return true
    }

    private fun findDecision(id: UUID): GuardrailDecision? =
        jdbcTemplate
            .query("SELECT * FROM decision WHERE id = ?", ::mapGuardrailDecision, id)
            .firstOrNull()

    private fun mapQueueItem(
        resultSet: ResultSet,
        @Suppress("UNUSED_PARAMETER")
        rowNumber: Int,
    ) = ApprovalQueueItem(
        approvalId = resultSet.getObject("approval_id", UUID::class.java),
        decisionId = resultSet.getObject("decision_id", UUID::class.java),
        messageId = DlqMessageId(resultSet.getObject("message_id", UUID::class.java)),
        reason = resultSet.getString("reason"),
        createdAt = resultSet.getTimestamp("created_at").toInstant(),
    )
}
