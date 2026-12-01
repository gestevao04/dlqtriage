package dev.dlqtriage.adapter.output.kafka

import dev.dlqtriage.application.port.output.ReprocessPort
import dev.dlqtriage.domain.agent.ReprocessResult
import dev.dlqtriage.domain.ingestion.DlqMessage
import dev.dlqtriage.domain.ingestion.PayloadEncoding
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.header.internals.RecordHeader
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

@Component
class KafkaReprocessAdapter(
    private val kafkaTemplate: KafkaTemplate<String, ByteArray>,
    private val properties: ReprocessProperties,
) : ReprocessPort {
    override fun reprocess(
        message: DlqMessage,
        idempotencyKey: UUID,
    ): ReprocessResult {
        if (properties.topic.isBlank()) {
            return ReprocessResult.Failed("Reprocessing target topic is not configured.")
        }

        return try {
            val record: ProducerRecord<String, ByteArray> =
                ProducerRecord(
                    properties.topic,
                    null,
                    null,
                    message.messageKey ?: idempotencyKey.toString(),
                    message.payload.toKafkaBytes(message.payloadEncoding),
                )
            message.headers.forEach { (key, value) ->
                record.headers().add(RecordHeader(key, value.toByteArray(StandardCharsets.UTF_8)))
            }
            record.headers().add(
                RecordHeader(IDEMPOTENCY_HEADER, idempotencyKey.toString().toByteArray(StandardCharsets.UTF_8)),
            )
            kafkaTemplate
                .send(record)
                .orTimeout(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .join()
            ReprocessResult.Reprocessed
        } catch (exception: InterruptedException) {
            Thread.currentThread().interrupt()
            logger.error("Kafka reprocessing was interrupted for message {}.", message.id.value, exception)
            ReprocessResult.Failed("Kafka reprocessing was interrupted.")
        } catch (exception: TimeoutException) {
            logger.error("Kafka reprocessing timed out for message {}.", message.id.value, exception)
            ReprocessResult.Failed("Kafka reprocessing timed out.")
        } catch (exception: CompletionException) {
            logger.error("Kafka reprocessing failed for message {}.", message.id.value, exception)
            ReprocessResult.Failed("Kafka reprocessing failed.")
        } catch (exception: CancellationException) {
            logger.error("Kafka reprocessing failed for message {}.", message.id.value, exception)
            ReprocessResult.Failed("Kafka reprocessing failed.")
        } catch (exception: IllegalArgumentException) {
            logger.error("Kafka reprocessing payload was invalid for message {}.", message.id.value, exception)
            ReprocessResult.Failed("Kafka reprocessing payload was invalid.")
        }
    }

    private fun String.toKafkaBytes(encoding: PayloadEncoding): ByteArray =
        when (encoding) {
            PayloadEncoding.TEXT -> toByteArray(StandardCharsets.UTF_8)
            PayloadEncoding.BASE64 -> Base64.getDecoder().decode(this)
        }

    private companion object {
        const val IDEMPOTENCY_HEADER = "dlqtriage-idempotency-key"
        const val SEND_TIMEOUT_SECONDS = 10L
        val logger = LoggerFactory.getLogger(KafkaReprocessAdapter::class.java)
    }
}
