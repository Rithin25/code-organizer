package com.codeorganizer.service;

import com.codeorganizer.entity.OutboxEvent;
import com.codeorganizer.entity.OutboxStatus;
import com.codeorganizer.messaging.ClaimedOutboxEvent;
import com.codeorganizer.repository.OutboxEventRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class OutboxClaimService {

    private final OutboxEventRepository repository;

    public OutboxClaimService(OutboxEventRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public List<ClaimedOutboxEvent> claimBatch(String workerId, int batchSize, Duration claimTimeout) {
        LocalDateTime now = LocalDateTime.now();
        repository.releaseExpiredClaims(
                now, now.minus(claimTimeout), OutboxStatus.PENDING, OutboxStatus.PROCESSING);

        List<OutboxEvent> candidates = repository.findPublishable(
                OutboxStatus.PENDING, now, PageRequest.of(0, batchSize));
        List<ClaimedOutboxEvent> claimed = new ArrayList<>();
        for (OutboxEvent candidate : candidates) {
            int updated = repository.claim(
                    candidate.getId(), workerId, now, OutboxStatus.PENDING, OutboxStatus.PROCESSING);
            if (updated == 1) {
                claimed.add(new ClaimedOutboxEvent(
                        candidate.getId(), candidate.getAggregateId(), candidate.getPayload(), candidate.getAttempts()));
            }
        }
        return claimed;
    }

    @Transactional
    public void markPublished(String eventId, String workerId) {
        repository.markPublished(
                eventId, workerId, LocalDateTime.now(), OutboxStatus.PROCESSING, OutboxStatus.PUBLISHED);
    }

    @Transactional
    public void markFailed(ClaimedOutboxEvent event,
                           String workerId,
                           LocalDateTime nextAttemptAt,
                           String lastError) {
        repository.markFailed(
                event.id(), workerId, event.attempts() + 1, nextAttemptAt, lastError,
                OutboxStatus.PENDING, OutboxStatus.PROCESSING);
    }
}
