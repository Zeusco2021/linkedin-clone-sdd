package com.linkedinclone.common.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Saves domain events to the outbox table within the same DB transaction
 * as the business operation, guaranteeing at-least-once delivery to Kafka.
 *
 * Usage: call {@link #publish} inside the same @Transactional method that
 * modifies your aggregate. The OutboxPoller will pick it up asynchronously.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxEventPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    /**
     * Persists an event to the outbox table.
     * Must be called within an active transaction (MANDATORY propagation is NOT enforced
     * here to allow flexibility, but callers should ensure transactional context).
     *
     * @param aggregateType e.g. "User", "Post"
     * @param aggregateId   ID of the aggregate root
     * @param eventType     Kafka topic name (use {@link com.linkedinclone.common.kafka.KafkaTopics})
     * @param payload       Event payload object (will be serialized to JSON)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent publish(String aggregateType, String aggregateId, String eventType, Object payload) {
        String json = serialize(payload);

        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(json)
                .status(OutboxEvent.OutboxStatus.PENDING)
                .build();

        OutboxEvent saved = outboxEventRepository.save(event);
        log.debug("Outbox event saved: id={}, type={}, aggregate={}/{}",
                saved.getId(), eventType, aggregateType, aggregateId);
        return saved;
    }

    /**
     * Convenience overload that accepts a pre-serialized JSON string.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public OutboxEvent publishRaw(String aggregateType, String aggregateId, String eventType, String jsonPayload) {
        OutboxEvent event = OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .eventType(eventType)
                .payload(jsonPayload)
                .status(OutboxEvent.OutboxStatus.PENDING)
                .build();

        return outboxEventRepository.save(event);
    }

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to serialize outbox event payload", e);
        }
    }
}
