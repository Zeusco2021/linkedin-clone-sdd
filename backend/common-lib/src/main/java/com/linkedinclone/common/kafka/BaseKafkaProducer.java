package com.linkedinclone.common.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

/**
 * Base class for Kafka producers with standardized error handling and logging.
 * Configured with acks=all, enable.idempotence=true, retries=3 (see KafkaConfig).
 */
@Slf4j
@RequiredArgsConstructor
public abstract class BaseKafkaProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * Sends a message to the given topic with the provided key.
     *
     * @param topic   Kafka topic name (use {@link KafkaTopics} constants)
     * @param key     Partition key (e.g. aggregateId)
     * @param payload Message payload
     */
    protected void send(String topic, String key, Object payload) {
        CompletableFuture<SendResult<String, Object>> future = kafkaTemplate.send(topic, key, payload);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to send message to topic '{}' with key '{}': {}",
                        topic, key, ex.getMessage(), ex);
                handleSendFailure(topic, key, payload, ex);
            } else {
                log.debug("Message sent to topic '{}' partition {} offset {}",
                        topic,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }

    /**
     * Sends a message without a key (Kafka will assign partition via round-robin).
     */
    protected void send(String topic, Object payload) {
        send(topic, null, payload);
    }

    /**
     * Sends a message and blocks until the broker acknowledges it.
     * Use only when synchronous confirmation is required.
     */
    protected SendResult<String, Object> sendSync(String topic, String key, Object payload) {
        try {
            return kafkaTemplate.send(topic, key, payload).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KafkaProducerException("Interrupted while sending to topic: " + topic, e);
        } catch (Exception e) {
            throw new KafkaProducerException("Failed to send message to topic: " + topic, e);
        }
    }

    /**
     * Override to add custom failure handling (e.g. persist to outbox, alert).
     * Default implementation just logs the error.
     */
    protected void handleSendFailure(String topic, String key, Object payload, Throwable ex) {
        log.error("Unhandled Kafka send failure — topic: '{}', key: '{}'", topic, key);
    }

    public static class KafkaProducerException extends RuntimeException {
        public KafkaProducerException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
