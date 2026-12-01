package dev.dlqtriage.adapter.config

import dev.dlqtriage.adapter.output.kafka.ReprocessProperties
import dev.dlqtriage.application.agent.InvestigationRecorder
import dev.dlqtriage.application.agent.InvestigationRuntime
import dev.dlqtriage.domain.agent.GuardrailLimits
import dev.dlqtriage.domain.agent.GuardrailPolicy
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(AgentGuardrailProperties::class, ReprocessProperties::class)
class GuardrailConfiguration {
    @Bean
    fun guardrailLimits(properties: AgentGuardrailProperties): GuardrailLimits = properties.toLimits()

    @Bean
    fun guardrailPolicy(limits: GuardrailLimits) = GuardrailPolicy(limits)

    @Bean
    fun investigationRuntime(
        limits: GuardrailLimits,
        recorder: InvestigationRecorder,
    ) = InvestigationRuntime(limits.maxSteps, recorder)
}
