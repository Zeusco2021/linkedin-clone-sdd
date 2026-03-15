package com.linkedinclone.common.outbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Polls the outbox table every 1000ms and publishes pending events to Kafka.
 * Processes up to 100 events per cycle. Failed events are retried up to 3 times.
 *
 * Enable scheduling in your service with @EnableScheduling on a @Configuration class.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxPoller {

    private static final int BATCH_SIZE   = 100;
    private static final int MAX_RETRIES  = 3;

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Scheduled(fixedDelay = 1000)
    @Transactional
    public void pollAndPublish() {
        List<OutboxEvent> pending = outboxEventRepository.findByStatusOrderByCreatedAtAsc(
                OutboxEvent.OutboxStatus.PENDING,
                PageRequest.of(0, BATCH_SIZE)
        );

        if (pending.isEmpty()) {
            return;
        }

        log.debug("OutboxPoller: processing {} pending events", pending.size());
        processEvents(pending);
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void retryFailed() {
        List<OutboxEvent> retryable = outboxEventRepository.findRetryableEvents(
                MAX_RETRIES,
                PageRequest.of(0, BATCH_SIZE)
        );

        if (retryable.isEmpty()) {
            return;
        }

        log.info("OutboxPoller: retrying {} failed events", retryable.size());
        processEvents(retryable);
    }

    private void processEvents(List<OutboxEvent> events) {
        List<UUID> successIds = new java.util.ArrayList<>();
        List<UUID> failedIds  = new java.util.ArrayList<>();

        for (OutboxEvent event : events) {
            try {
                kafkaTemplate.send(event.getEventType(), event.getAggregateId(), event.getPayload()).get();
                successIds.add(event.getId());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("OutboxPoller interrupted while sending event {}", event.getId());
                failedIds.add(event.getId());
                break;
            } catch (Exception e) {
                log.error("OutboxPoller failed to publish event {} (type={}, retries={}): {}",
                        event.getId(), event.getEventType(), event.getRetryCount(), e.getMessage());
                failedIds.add(event.getId());
            }
        }

        if (!successIds.isEmpty()) {
            outboxEventRepository.markAsProcessed(successIds);
        }
        if (!failedIds.isEmpty()) {
            outboxEventRepository.markAsFailed(failedIds);
        }
    }
}
