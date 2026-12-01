package dev.dlqtriage.domain.agent

import dev.dlqtriage.domain.classification.ExpectedAction
import dev.dlqtriage.domain.classification.FailureClass
import dev.dlqtriage.domain.ingestion.DlqMessageId
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

class GuardrailPolicyTest {
    @Test
    fun suggestModeQueuesEligibleReprocessingForHumanApproval() {
        val evaluation = GuardrailPolicy(GuardrailLimits()).evaluate(investigation())

        assertThat(evaluation.action).isEqualTo(ExpectedAction.REPROCESS)
        assertThat(evaluation.status).isEqualTo(GuardrailStatus.AWAITING_APPROVAL)
        assertThat(evaluation.reason).contains("human approval")
    }

    @Test
    fun autoModeAllowsOnlyEligibleReprocessing() {
        val policy =
            GuardrailPolicy(
                GuardrailLimits(
                    autonomy = AgentAutonomy.AUTO,
                    confidenceThreshold = 0.8,
                ),
            )

        val eligible = policy.evaluate(investigation())
        val lowConfidence =
            policy.evaluate(investigation(confidence = 0.79))
        val businessFailure =
            policy.evaluate(
                investigation(
                    failureClass = FailureClass.VALIDATION_ERROR,
                    action = ExpectedAction.ESCALATE,
                ),
            )

        assertThat(eligible.status).isEqualTo(GuardrailStatus.REPROCESSING)
        assertThat(lowConfidence.action).isEqualTo(ExpectedAction.ESCALATE)
        assertThat(lowConfidence.status).isEqualTo(GuardrailStatus.ESCALATED)
        assertThat(businessFailure.status).isEqualTo(GuardrailStatus.ESCALATED)
    }

    @Test
    fun allNonTransientFailureClassesAreDeniedReprocessing() {
        FailureClass.entries
            .filter { it != FailureClass.TRANSIENT_INFRASTRUCTURE }
            .forEach { failureClass ->
                val evaluation =
                    GuardrailPolicy(GuardrailLimits(autonomy = AgentAutonomy.AUTO))
                        .evaluate(
                            investigation(
                                failureClass = failureClass,
                                action = failureClass.expectedAction,
                            ),
                        )

                assertThat(evaluation.action)
                    .describedAs("Action for $failureClass")
                    .isEqualTo(ExpectedAction.ESCALATE)
                assertThat(evaluation.status)
                    .describedAs("Status for $failureClass")
                    .isEqualTo(GuardrailStatus.ESCALATED)
            }
    }

    @Test
    fun offModeNeverReprocesses() {
        val evaluation =
            GuardrailPolicy(GuardrailLimits(autonomy = AgentAutonomy.OFF))
                .evaluate(investigation())

        assertThat(evaluation.action).isEqualTo(ExpectedAction.ESCALATE)
        assertThat(evaluation.status).isEqualTo(GuardrailStatus.ESCALATED)
    }

    @Test
    fun exceedingStepOrCostLimitsEscalates() {
        val tooManySteps =
            GuardrailPolicy(GuardrailLimits(autonomy = AgentAutonomy.AUTO, maxSteps = 1))
                .evaluate(investigation(stepCount = 2))
        val tooExpensive =
            GuardrailPolicy(
                GuardrailLimits(
                    autonomy = AgentAutonomy.AUTO,
                    maxCostPerMessage = BigDecimal("0.001"),
                    inputCostPerThousandTokens = BigDecimal("1"),
                ),
            ).evaluate(investigation(inputTokens = 2))

        assertThat(tooManySteps.status).isEqualTo(GuardrailStatus.ESCALATED)
        assertThat(tooManySteps.reason).contains("step limit")
        assertThat(tooExpensive.status).isEqualTo(GuardrailStatus.ESCALATED)
        assertThat(tooExpensive.estimatedCost).isEqualByComparingTo("0.00200000")
    }

    @Test
    fun limitsRejectInvalidConfiguration() {
        assertThatThrownBy { GuardrailLimits(confidenceThreshold = 1.1) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { GuardrailLimits(maxSteps = 0) }
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { GuardrailLimits(maxCostPerMessage = BigDecimal("-0.01")) }
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    private fun investigation(
        failureClass: FailureClass = FailureClass.TRANSIENT_INFRASTRUCTURE,
        action: ExpectedAction = ExpectedAction.REPROCESS,
        confidence: Double = 0.9,
        stepCount: Int = 1,
        inputTokens: Int = 1,
    ): AgentInvestigation {
        val runId = UUID.randomUUID()
        val startedAt = Instant.EPOCH
        return AgentInvestigation(
            run =
                AgentRun(
                    id = runId,
                    messageId = DlqMessageId(UUID.randomUUID()),
                    promptVersion = "investigator-v1",
                    decision =
                        AgentDecision(
                            classification = failureClass,
                            confidence = confidence,
                            evidence = listOf("Synthetic fixture"),
                            suggestedAction = action,
                            reasoningSummary = "Synthetic diagnosis.",
                        ),
                    status = AgentRunStatus.COMPLETED,
                    startedAt = startedAt,
                    completedAt = startedAt,
                    inputTokens = inputTokens,
                    outputTokens = 0,
                ),
            steps =
                (1..stepCount).map { sequence ->
                    AgentStep(
                        runId = runId,
                        sequence = sequence,
                        summarizedInput = "Synthetic message.",
                        toolCalled = null,
                        summarizedResult = "Decision produced.",
                        inputTokens = 0,
                        outputTokens = 0,
                        durationMillis = 0,
                    )
                },
        )
    }
}
