package dev.dlqtriage.application.action

import dev.dlqtriage.application.port.input.ActionExecutionResult
import dev.dlqtriage.application.port.output.DecisionRepository
import dev.dlqtriage.application.port.output.MessageLookupPort
import dev.dlqtriage.application.port.output.ReprocessPort
import dev.dlqtriage.domain.agent.GuardrailDecision
import dev.dlqtriage.domain.agent.GuardrailStatus
import dev.dlqtriage.domain.agent.ReprocessResult
import dev.dlqtriage.domain.classification.ExpectedAction
import dev.dlqtriage.domain.ingestion.DlqMessage
import dev.dlqtriage.domain.ingestion.DlqMessageId
import dev.dlqtriage.domain.ingestion.DlqMessageStatus
import dev.dlqtriage.domain.ingestion.PayloadEncoding
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

class ExecuteActionServiceTest {
    @Test
    fun claimsAndExecutesAnActionOnlyOnce() {
        val decision = pendingDecision()
        val message = testMessage(decision.messageId)
        val decisions = mockk<DecisionRepository>()
        val messageLookup = mockk<MessageLookupPort>()
        val reprocessor = mockk<ReprocessPort>()
        every { decisions.claimForExecution(decision.id) } returns
            decision.copy(status = GuardrailStatus.EXECUTING) andThen null
        every { messageLookup.findById(decision.messageId) } returns message
        every { reprocessor.reprocess(message, decision.id) } returns ReprocessResult.Reprocessed
        every { decisions.updateStatus(decision.id, GuardrailStatus.REPROCESSED, any()) } returns true
        val service = ExecuteActionService(decisions, messageLookup, reprocessor)

        assertThat(service.execute(decision.id)).isEqualTo(ActionExecutionResult.Completed)
        assertThat(service.execute(decision.id)).isEqualTo(ActionExecutionResult.NotExecutable)
        verify(exactly = 1) { reprocessor.reprocess(message, decision.id) }
        verify(exactly = 1) { decisions.updateStatus(decision.id, GuardrailStatus.REPROCESSED, any()) }
    }

    @Test
    fun failedReprocessingIsRecordedAndReported() {
        val decision = pendingDecision()
        val message = testMessage(decision.messageId)
        val decisions = mockk<DecisionRepository>()
        val messageLookup = mockk<MessageLookupPort>()
        val reprocessor = mockk<ReprocessPort>()
        every { decisions.claimForExecution(decision.id) } returns decision.copy(status = GuardrailStatus.EXECUTING)
        every { messageLookup.findById(decision.messageId) } returns message
        every { reprocessor.reprocess(message, decision.id) } returns ReprocessResult.Failed("broker unavailable")
        every { decisions.updateStatus(decision.id, GuardrailStatus.FAILED, "broker unavailable") } returns true

        val result = ExecuteActionService(decisions, messageLookup, reprocessor).execute(decision.id)

        assertThat(result).isEqualTo(ActionExecutionResult.Failed("broker unavailable"))
        verify(exactly = 1) { decisions.updateStatus(decision.id, GuardrailStatus.FAILED, "broker unavailable") }
    }

    private fun pendingDecision() =
        GuardrailDecision(
            id = UUID.randomUUID(),
            agentRunId = UUID.randomUUID(),
            messageId = DlqMessageId(UUID.randomUUID()),
            action = ExpectedAction.REPROCESS,
            status = GuardrailStatus.REPROCESSING,
            estimatedCost = BigDecimal.ZERO,
            reason = "Approved.",
            createdAt = Instant.EPOCH,
        )

    private fun testMessage(id: DlqMessageId) =
        DlqMessage(
            id = id,
            messageKey = "record-1",
            sourceTopic = "dlq.test",
            partition = 0,
            offset = 1,
            payload = """{"id":"record-1"}""",
            payloadEncoding = PayloadEncoding.TEXT,
            payloadInvalid = false,
            headers = emptyMap(),
            errorClass = "TimeoutException",
            errorMessage = null,
            stackTrace = null,
            receivedAt = Instant.EPOCH,
            status = DlqMessageStatus.RECEIVED,
        )
}
