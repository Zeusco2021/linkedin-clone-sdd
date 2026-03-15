package com.linkedinclone.post.kafka;

import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.post.service.FeedService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Invalida el caché de feed cuando:
 * - Se acepta una nueva conexión (user.connection.accepted)
 * - Se crea un nuevo post (post.created)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FeedInvalidationConsumer {

    private final FeedService feedService;

    @KafkaListener(
        topics = KafkaTopics.USER_CONNECTION_ACCEPTED,
        groupId = "post-service-feed",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void onConnectionAccepted(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        Map<String, Object> payload = record.value();
        try {
            Long requesterId = Long.valueOf(payload.get("requesterId").toString());
            Long addresseeId = Long.valueOf(payload.get("addresseeId").toString());
            feedService.evictFeedCache(requesterId);
            feedService.evictFeedCache(addresseeId);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error invalidando feed por conexión aceptada: {}", e.getMessage(), e);
            throw e;
        }
    }

    @KafkaListener(
        topics = KafkaTopics.POST_CREATED,
        groupId = "post-service-feed",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void onPostCreated(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        Map<String, Object> payload = record.value();
        try {
            Long authorId = Long.valueOf(payload.get("authorId").toString());
            feedService.evictFeedCache(authorId);
            ack.acknowledge();
        } catch (Exception e) {
            log.error("Error invalidando feed por post creado: {}", e.getMessage(), e);
            throw e;
        }
    }
}
