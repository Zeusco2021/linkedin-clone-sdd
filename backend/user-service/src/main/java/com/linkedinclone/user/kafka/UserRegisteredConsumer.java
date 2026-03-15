package com.linkedinclone.user.kafka;

import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.user.service.UserCommandService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Escucha el evento user.registered publicado por auth-service
 * y crea el perfil inicial del usuario en user-service.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserRegisteredConsumer {

    private final UserCommandService userCommandService;

    @KafkaListener(
        topics = KafkaTopics.USER_REGISTERED,
        groupId = "${spring.kafka.consumer.group-id}",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void onUserRegistered(ConsumerRecord<String, Map<String, Object>> record, Acknowledgment ack) {
        Map<String, Object> payload = record.value();
        log.info("Evento user.registered recibido: offset={}, payload={}", record.offset(), payload);

        try {
            Long userId   = Long.valueOf(payload.get("userId").toString());
            String email  = (String) payload.get("email");
            String name   = (String) payload.getOrDefault("fullName", email);

            userCommandService.createInitialProfile(userId, email, name);
            ack.acknowledge();

        } catch (Exception e) {
            log.error("Error procesando user.registered: {}", e.getMessage(), e);
            // No hacer ack → Kafka reintentará; DLQ configurado en application.yml
            throw e;
        }
    }
}
