package com.linkedinclone.auth.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring scheduling so the OutboxPoller from common-lib
 * can pick up and publish pending outbox events to Kafka.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
