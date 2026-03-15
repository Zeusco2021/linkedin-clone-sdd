package com.linkedinclone.user.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkedinclone.common.exception.BusinessException;
import com.linkedinclone.common.exception.ResourceNotFoundException;
import com.linkedinclone.common.kafka.KafkaTopics;
import com.linkedinclone.common.outbox.OutboxEventPublisher;
import com.linkedinclone.user.domain.model.Connection;
import com.linkedinclone.user.domain.model.Connection.Status;
import com.linkedinclone.user.domain.model.UserProfile;
import com.linkedinclone.user.dto.response.ConnectionResponse;
import com.linkedinclone.user.dto.response.UserProfileResponse;
import com.linkedinclone.user.mapper.UserProfileMapper;
import com.linkedinclone.user.repository.ConnectionRepository;
import com.linkedinclone.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Manages user connections: request, accept, remove, block, and suggestions.
 * Publishes Kafka events via Outbox Pattern for all state changes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConnectionService {

    private static final String SUGGESTIONS_CACHE_PREFIX = "user:suggestions:";
    private static final long   SUGGESTIONS_CACHE_TTL_HOURS = 1;

    private final ConnectionRepository    connectionRepository;
    private final UserProfileRepository   profileRepository;
    private final OutboxEventPublisher    outboxEventPublisher;
    private final UserProfileMapper       mapper;
    private final AuditLogService         auditLogService;
    private final ObjectMapper            objectMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    // -------------------------------------------------------------------------
    // Request connection
    // -------------------------------------------------------------------------

    @Transactional
    public ConnectionResponse requestConnection(Long requesterId, Long addresseeId) {
        if (requesterId.equals(addresseeId)) {
            throw new BusinessException("Cannot connect with yourself", "SELF_CONNECTION", HttpStatus.BAD_REQUEST);
        }

        Optional<Connection> existing = connectionRepository.findBetween(requesterId, addresseeId);
        if (existing.isPresent()) {
            Connection conn = existing.get();
            if (conn.getStatus() == Status.BLOCKED) {
                throw new BusinessException("Connection is blocked", "CONNECTION_BLOCKED", HttpStatus.FORBIDDEN);
            }
            if (conn.getStatus() == Status.ACCEPTED) {
                throw new BusinessException("Already connected", "ALREADY_CONNECTED", HttpStatus.CONFLICT);
            }
            if (conn.getStatus() == Status.PENDING) {
                throw new BusinessException("Connection request already pending", "REQUEST_PENDING", HttpStatus.CONFLICT);
            }
        }

        UserProfile requester = findProfile(requesterId);
        findProfile(addresseeId); // validate addressee exists

        Connection connection = Connection.builder()
                .requesterId(requesterId)
                .addresseeId(addresseeId)
                .status(Status.PENDING)
                .build();
        connection = connectionRepository.save(connection);

        outboxEventPublisher.publish(
                "Connection", connection.getId().toString(),
                KafkaTopics.USER_CONNECTION_REQUESTED,
                Map.of(
                        "connectionId", connection.getId(),
                        "requesterId", requesterId,
                        "addresseeId", addresseeId
                )
        );

        auditLogService.logAction(requesterId, "CONNECTION_REQUESTED",
                "Requested connection with userId=" + addresseeId);

        evictSuggestionsCache(requesterId);
        evictSuggestionsCache(addresseeId);

        return buildConnectionResponse(connection, addresseeId, requester);
    }

    // -------------------------------------------------------------------------
    // Accept connection
    // -------------------------------------------------------------------------

    @Transactional
    public ConnectionResponse acceptConnection(Long userId, Long connectionId) {
        Connection connection = connectionRepository.findById(connectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Connection not found: " + connectionId));

        if (!connection.getAddresseeId().equals(userId)) {
            throw new BusinessException("Not authorized to accept this connection",
                    "UNAUTHORIZED", HttpStatus.FORBIDDEN);
        }

        if (connection.getStatus() != Status.PENDING) {
            throw new BusinessException("Connection is not in PENDING state",
                    "INVALID_STATE", HttpStatus.CONFLICT);
        }

        connection.setStatus(Status.ACCEPTED);
        connection = connectionRepository.save(connection);

        outboxEventPublisher.publish(
                "Connection", connection.getId().toString(),
                KafkaTopics.USER_CONNECTION_ACCEPTED,
                Map.of(
                        "connectionId", connection.getId(),
                        "requesterId", connection.getRequesterId(),
                        "addresseeId", connection.getAddresseeId()
                )
        );

        auditLogService.logAction(userId, "CONNECTION_ACCEPTED",
                "Accepted connection id=" + connectionId);

        evictSuggestionsCache(connection.getRequesterId());
        evictSuggestionsCache(connection.getAddresseeId());

        UserProfile requesterProfile = findProfile(connection.getRequesterId());
        return buildConnectionResponse(connection, connection.getRequesterId(), requesterProfile);
    }

    // -------------------------------------------------------------------------
    // Remove connection
    // -------------------------------------------------------------------------

    @Transactional
    public void removeConnection(Long userId, Long targetId) {
        Connection connection = connectionRepository.findBetween(userId, targetId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No connection found between userId=" + userId + " and targetId=" + targetId));

        if (connection.getStatus() == Status.BLOCKED) {
            throw new BusinessException("Cannot remove a blocked connection",
                    "CONNECTION_BLOCKED", HttpStatus.CONFLICT);
        }

        connectionRepository.delete(connection);

        outboxEventPublisher.publish(
                "Connection", connection.getId().toString(),
                KafkaTopics.USER_CONNECTION_REMOVED,
                Map.of(
                        "connectionId", connection.getId(),
                        "userId1", userId,
                        "userId2", targetId
                )
        );

        auditLogService.logAction(userId, "CONNECTION_REMOVED",
                "Removed connection with userId=" + targetId);

        evictSuggestionsCache(userId);
        evictSuggestionsCache(targetId);
    }

    // -------------------------------------------------------------------------
    // Block user
    // -------------------------------------------------------------------------

    @Transactional
    public void blockUser(Long userId, Long targetId) {
        if (userId.equals(targetId)) {
            throw new BusinessException("Cannot block yourself", "SELF_BLOCK", HttpStatus.BAD_REQUEST);
        }

        Optional<Connection> existing = connectionRepository.findBetween(userId, targetId);

        Connection connection;
        if (existing.isPresent()) {
            connection = existing.get();
            connection.setStatus(Status.BLOCKED);
            if (!connection.getRequesterId().equals(userId)) {
                connection.setRequesterId(userId);
                connection.setAddresseeId(targetId);
            }
            connectionRepository.save(connection);
        } else {
            connection = Connection.builder()
                    .requesterId(userId)
                    .addresseeId(targetId)
                    .status(Status.BLOCKED)
                    .build();
            connectionRepository.save(connection);
        }

        auditLogService.logAction(userId, "USER_BLOCKED", "Blocked userId=" + targetId);

        evictSuggestionsCache(userId);
        evictSuggestionsCache(targetId);

        log.info("User {} blocked user {}", userId, targetId);
    }

    // -------------------------------------------------------------------------
    // Get connections (paginated)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<ConnectionResponse> getConnections(Long userId, Pageable pageable) {
        return connectionRepository.findAcceptedByUserId(userId, pageable)
                .map(conn -> {
                    Long otherId = conn.getRequesterId().equals(userId)
                            ? conn.getAddresseeId()
                            : conn.getRequesterId();
                    UserProfile other = profileRepository.findByUserId(otherId).orElse(null);
                    return buildConnectionResponse(conn, otherId, other);
                });
    }

    // -------------------------------------------------------------------------
    // Suggestions (friends-of-friends with 1h cache)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<UserProfileResponse> getSuggestions(Long userId, int limit) {
        String cacheKey = SUGGESTIONS_CACHE_PREFIX + userId;

        Object cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            log.debug("Suggestions cache HIT for userId={}", userId);
            try {
                List<?> rawList = (List<?>) cached;
                return rawList.stream()
                        .limit(limit)
                        .map(item -> objectMapper.convertValue(item, UserProfileResponse.class))
                        .collect(Collectors.toList());
            } catch (Exception e) {
                log.warn("Failed to deserialize suggestions from cache, recomputing: {}", e.getMessage());
            }
        }

        List<UserProfileResponse> suggestions = computeSuggestions(userId, limit * 3);

        redisTemplate.opsForValue().set(cacheKey, suggestions,
                SUGGESTIONS_CACHE_TTL_HOURS, TimeUnit.HOURS);

        return suggestions.stream().limit(limit).collect(Collectors.toList());
    }

    // -------------------------------------------------------------------------
    // Friends-of-friends algorithm
    // -------------------------------------------------------------------------

    private List<UserProfileResponse> computeSuggestions(Long userId, int maxResults) {
        List<Long> directConnections = connectionRepository.findAcceptedConnectionIds(userId);
        List<Long> blocked = connectionRepository.findBlockedByUser(userId);

        Set<Long> excluded = new HashSet<>(directConnections);
        excluded.addAll(blocked);
        excluded.add(userId);

        Map<Long, Long> mutualCounts = new HashMap<>();
        for (Long friendId : directConnections) {
            List<Long> friendsOfFriend = connectionRepository.findAcceptedConnectionIds(friendId);
            for (Long fof : friendsOfFriend) {
                if (!excluded.contains(fof)) {
                    mutualCounts.merge(fof, 1L, Long::sum);
                }
            }
        }

        List<Long> suggestedIds = mutualCounts.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                .limit(maxResults)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        List<UserProfileResponse> result = new ArrayList<>();
        for (Long suggestedId : suggestedIds) {
            profileRepository.findByUserId(suggestedId).ifPresent(profile ->
                    result.add(mapper.toResponse(profile)));
        }

        return result;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private UserProfile findProfile(Long userId) {
        return profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User profile not found for userId=" + userId));
    }

    private ConnectionResponse buildConnectionResponse(Connection connection, Long otherUserId,
                                                        UserProfile otherProfile) {
        return ConnectionResponse.builder()
                .connectionId(connection.getId())
                .userId(otherUserId)
                .fullName(otherProfile != null ? otherProfile.getFullName() : null)
                .headline(otherProfile != null ? otherProfile.getHeadline() : null)
                .profilePhoto(otherProfile != null ? otherProfile.getProfilePhoto() : null)
                .status(connection.getStatus().name())
                .connectedAt(connection.getCreatedAt())
                .build();
    }

    private void evictSuggestionsCache(Long userId) {
        redisTemplate.delete(SUGGESTIONS_CACHE_PREFIX + userId);
    }
}
