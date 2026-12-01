package dev.dlqtriage.adapter.config

import dev.dlqtriage.domain.agent.AgentAutonomy
import dev.dlqtriage.domain.agent.GuardrailLimits
import org.springframework.boot.context.properties.ConfigurationProperties
import java.math.BigDecimal

@ConfigurationProperties("agent")
data class AgentGuardrailProperties(
    val autonomy: AgentAutonomy = AgentAutonomy.SUGGEST,
    val confidenceThreshold: Double = 0.8,
    val maxSteps: Int = 6,
    val maxCostPerMessage: BigDecimal = BigDecimal("1.00"),
    val inputCostPerThousandTokens: BigDecimal = BigDecimal.ZERO,
    val outputCostPerThousandTokens: BigDecimal = BigDecimal.ZERO,
) {
    fun toLimits() =
        GuardrailLimits(
            autonomy = autonomy,
            confidenceThreshold = confidenceThreshold,
            maxSteps = maxSteps,
            maxCostPerMessage = maxCostPerMessage,
            inputCostPerThousandTokens = inputCostPerThousandTokens,
            outputCostPerThousandTokens = outputCostPerThousandTokens,
        )
}
