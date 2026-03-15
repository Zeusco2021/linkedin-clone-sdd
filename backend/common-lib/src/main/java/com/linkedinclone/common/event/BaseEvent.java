package com.linkedinclone.common.event;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.Instant;
import java.util.UUID;

/**
 * Base class for all domain events published to Kafka.
 *
 * Fields:
 *   eventId     — unique identifier for this event instance
 *   eventType   — Kafka topic / event type name (e.g. "user.registered")
 *   timestamp   — when the event was created
 *   aggregateId — ID of the aggregate root that produced the event
 */
@Getter
@SuperBuilder
@NoArgsConstructor
@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, include = JsonTypeInfo.As.PROPERTY, property = "@class")
public abstract class BaseEvent {

    private String eventId;
    private String eventType;
    private Instant timestamp;
    private String aggregateId;

    /**
     * Initializes common fields. Call from subclass constructors or builders.
     */
    protected void initDefaults(String eventType, String aggregateId) {
        this.eventId     = UUID.randomUUID().toString();
        this.eventType   = eventType;
        this.timestamp   = Instant.now();
        this.aggregateId = aggregateId;
    }

    /**
     * Convenience factory for subclasses that don't use Lombok @SuperBuilder.
     */
    protected BaseEvent(String eventType, String aggregateId) {
        initDefaults(eventType, aggregateId);
    }
}
