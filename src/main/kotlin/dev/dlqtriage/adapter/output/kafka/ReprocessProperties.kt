package dev.dlqtriage.adapter.output.kafka

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("dlq.reprocess")
data class ReprocessProperties(
    val topic: String = "",
)
