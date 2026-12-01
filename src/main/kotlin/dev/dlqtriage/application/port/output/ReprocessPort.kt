package dev.dlqtriage.application.port.output

import dev.dlqtriage.domain.agent.ReprocessResult
import dev.dlqtriage.domain.ingestion.DlqMessage
import java.util.UUID

fun interface ReprocessPort {
    fun reprocess(
        message: DlqMessage,
        idempotencyKey: UUID,
    ): ReprocessResult
}
