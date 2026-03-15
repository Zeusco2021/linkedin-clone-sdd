package com.linkedinclone.common.featureflags;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.appconfigdata.AppConfigDataClient;
import software.amazon.awssdk.services.appconfigdata.model.GetLatestConfigurationRequest;
import software.amazon.awssdk.services.appconfigdata.model.StartConfigurationSessionRequest;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service that fetches feature flags from AWS AppConfig with a 30-second in-memory cache.
 * Falls back to {@code false} for all flags if AppConfig is unavailable.
 */
@Service
@EnableConfigurationProperties(AppConfigProperties.class)
public class FeatureFlagService {

    private static final Logger log = LoggerFactory.getLogger(FeatureFlagService.class);
    private static final long CACHE_TTL_SECONDS = 30;

    private final AppConfigProperties props;
    private final ObjectMapper objectMapper;

    // Cached flag values: flagName -> enabled
    private volatile Map<String, Boolean> cachedFlags = Collections.emptyMap();
    private volatile Instant cacheExpiry = Instant.EPOCH;

    // AppConfig session token (reused across polls)
    private volatile String sessionToken;

    private AppConfigDataClient appConfigClient;

    public FeatureFlagService(AppConfigProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() {
        try {
            String region = props.getRegion() != null ? props.getRegion() : "us-east-1";
            appConfigClient = AppConfigDataClient.builder()
                    .region(Region.of(region))
                    .credentialsProvider(DefaultCredentialsProvider.create())
                    .build();
            refreshConfig();
        } catch (Exception e) {
            log.warn("Failed to initialize AppConfig client — feature flags will default to false: {}", e.getMessage());
        }
    }

    /**
     * Returns whether the given feature flag is enabled.
     * Uses cached value if within TTL; otherwise fetches from AppConfig.
     */
    public boolean isEnabled(String featureName) {
        if (Instant.now().isAfter(cacheExpiry)) {
            refreshConfig();
        }
        return cachedFlags.getOrDefault(featureName, false);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private synchronized void refreshConfig() {
        // Double-checked: another thread may have refreshed while we waited
        if (Instant.now().isBefore(cacheExpiry)) return;

        try {
            if (sessionToken == null) {
                sessionToken = startSession();
            }

            var request = GetLatestConfigurationRequest.builder()
                    .configurationToken(sessionToken)
                    .build();

            var response = appConfigClient.getLatestConfiguration(request);

            // AppConfig returns the next token to use
            sessionToken = response.nextPollConfigurationToken();

            String configJson = response.configuration().asUtf8String();
            if (configJson != null && !configJson.isBlank()) {
                Map<String, Object> raw = objectMapper.readValue(
                        configJson, new TypeReference<>() {});
                Map<String, Boolean> flags = new ConcurrentHashMap<>();
                raw.forEach((key, value) -> {
                    if (value instanceof Boolean b) {
                        flags.put(key, b);
                    } else if (value instanceof Map<?, ?> nested) {
                        // Support {"enabled": true} per-flag objects
                        Object enabled = nested.get("enabled");
                        flags.put(key, Boolean.TRUE.equals(enabled));
                    }
                });
                cachedFlags = flags;
                log.debug("Feature flags refreshed: {}", flags);
            }

            cacheExpiry = Instant.now().plusSeconds(CACHE_TTL_SECONDS);

        } catch (Exception e) {
            log.warn("Failed to refresh feature flags from AppConfig — keeping previous values: {}", e.getMessage());
            // Extend cache to avoid hammering AppConfig on repeated failures
            cacheExpiry = Instant.now().plusSeconds(CACHE_TTL_SECONDS);
        }
    }

    private String startSession() {
        var sessionRequest = StartConfigurationSessionRequest.builder()
                .applicationIdentifier(props.getAppId())
                .configurationProfileIdentifier(props.getConfigProfileId())
                .environmentIdentifier(props.getEnvironmentId())
                .build();
        return appConfigClient.startConfigurationSession(sessionRequest).initialConfigurationToken();
    }
}
