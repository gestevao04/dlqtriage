package dev.dlqtriage.domain.agent

import dev.dlqtriage.domain.classification.ExpectedAction
import dev.dlqtriage.domain.classification.FailureClass
import java.math.BigDecimal
import java.math.RoundingMode

enum class AgentAutonomy {
    OFF,
    SUGGEST,
    AUTO,
}

enum class GuardrailStatus {
    ESCALATED,
    AWAITING_APPROVAL,
    REPROCESSING,
    EXECUTING,
    REPROCESSED,
    FAILED,
}

data class GuardrailLimits(
    val autonomy: AgentAutonomy = AgentAutonomy.SUGGEST,
    val confidenceThreshold: Double = 0.8,
    val maxSteps: Int = 6,
    val maxCostPerMessage: BigDecimal = BigDecimal("1.00"),
    val inputCostPerThousandTokens: BigDecimal = BigDecimal.ZERO,
    val outputCostPerThousandTokens: BigDecimal = BigDecimal.ZERO,
) {
    init {
        require(confidenceThreshold in 0.0..1.0)
        require(maxSteps > 0)
        require(maxCostPerMessage >= BigDecimal.ZERO)
        require(inputCostPerThousandTokens >= BigDecimal.ZERO)
        require(outputCostPerThousandTokens >= BigDecimal.ZERO)
    }
}

data class GuardrailEvaluation(
    val action: ExpectedAction,
    val status: GuardrailStatus,
    val estimatedCost: BigDecimal,
    val reason: String,
)

class GuardrailPolicy(
    private val limits: GuardrailLimits,
) {
    fun evaluate(investigation: AgentInvestigation): GuardrailEvaluation {
        val run = investigation.run
        val estimatedCost =
            limits.inputCostPerThousandTokens
                .multiply(BigDecimal.valueOf(run.inputTokens.toLong()))
                .add(
                    limits.outputCostPerThousandTokens
                        .multiply(BigDecimal.valueOf(run.outputTokens.toLong())),
                ).divide(THOUSAND, COST_SCALE, RoundingMode.HALF_UP)

        val rejectionReason =
            when {
                run.decision.suggestedAction != ExpectedAction.REPROCESS ->
                    run.decision.failureReason ?: "Investigation recommends escalation."
                run.decision.classification != FailureClass.TRANSIENT_INFRASTRUCTURE ->
                    "Only transient infrastructure failures may be reprocessed."
                run.decision.confidence < limits.confidenceThreshold ->
                    "Decision confidence is below the configured threshold."
                investigation.steps.size > limits.maxSteps ->
                    "Investigation exceeded the configured step limit."
                estimatedCost > limits.maxCostPerMessage ->
                    "Investigation exceeded the configured cost limit."
                limits.autonomy == AgentAutonomy.OFF ->
                    "Automated actions are disabled by policy."
                else -> null
            }

        if (rejectionReason != null) {
            return GuardrailEvaluation(
                action = ExpectedAction.ESCALATE,
                status = GuardrailStatus.ESCALATED,
                estimatedCost = estimatedCost,
                reason = rejectionReason,
            )
        }

        return when (limits.autonomy) {
            AgentAutonomy.OFF ->
                GuardrailEvaluation(
                    ExpectedAction.ESCALATE,
                    GuardrailStatus.ESCALATED,
                    estimatedCost,
                    "Automated actions are disabled by policy.",
                )
            AgentAutonomy.SUGGEST ->
                GuardrailEvaluation(
                    ExpectedAction.REPROCESS,
                    GuardrailStatus.AWAITING_APPROVAL,
                    estimatedCost,
                    "Reprocessing requires human approval.",
                )
            AgentAutonomy.AUTO ->
                GuardrailEvaluation(
                    ExpectedAction.REPROCESS,
                    GuardrailStatus.REPROCESSING,
                    estimatedCost,
                    "Reprocessing is permitted by policy.",
                )
        }
    }

    private companion object {
        val THOUSAND: BigDecimal = BigDecimal("1000")
        const val COST_SCALE = 8
    }
}
