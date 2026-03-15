package com.linkedinclone.common.outbox;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Fetch pending events ordered by creation time (oldest first).
     * Used by the OutboxPoller to process events in order.
     */
    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(
            OutboxEvent.OutboxStatus status,
            Pageable pageable
    );

    /**
     * Fetch failed events that still have retries left.
     */
    @Query("SELECT e FROM OutboxEvent e WHERE e.status = 'FAILED' AND e.retryCount < :maxRetries ORDER BY e.createdAt ASC")
    List<OutboxEvent> findRetryableEvents(@Param("maxRetries") int maxRetries, Pageable pageable);

    /**
     * Bulk-mark events as PROCESSED.
     */
    @Modifying
    @Query("UPDATE OutboxEvent e SET e.status = 'PROCESSED', e.processedAt = CURRENT_TIMESTAMP WHERE e.id IN :ids")
    int markAsProcessed(@Param("ids") List<UUID> ids);

    /**
     * Bulk-mark events as FAILED and increment retry count.
     */
    @Modifying
    @Query("UPDATE OutboxEvent e SET e.status = 'FAILED', e.retryCount = e.retryCount + 1 WHERE e.id IN :ids")
    int markAsFailed(@Param("ids") List<UUID> ids);
}
