package com.codeorganizer.repository;

import com.codeorganizer.entity.OutboxEvent;
import com.codeorganizer.entity.OutboxStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class OutboxEventRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private OutboxEventRepository repository;

    @Test
    void findPublishable_ReturnsOnlyDuePendingEventsOldestFirst() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 4, 12, 0);
        persist("due-newer", OutboxStatus.PENDING, now.minusMinutes(1), now.minusSeconds(1));
        persist("due-older", OutboxStatus.PENDING, now.minusMinutes(2), now.minusSeconds(1));
        persist("future", OutboxStatus.PENDING, now.minusMinutes(3), now.plusMinutes(1));
        persist("published", OutboxStatus.PUBLISHED, now.minusMinutes(4), now.minusSeconds(1));
        entityManager.flush();
        entityManager.clear();

        List<OutboxEvent> events = repository.findPublishable(
                OutboxStatus.PENDING, now, PageRequest.of(0, 50));

        assertThat(events).extracting(OutboxEvent::getId)
                .containsExactly("due-older", "due-newer");
    }

    @Test
    void claim_UsesCompareAndSetSoOnlyOneWorkerWins() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 4, 12, 0);
        persist("event-1", OutboxStatus.PENDING, now.minusMinutes(1), now.minusSeconds(1));
        entityManager.flush();
        entityManager.clear();

        int firstClaim = repository.claim(
                "event-1", "worker-1", now, OutboxStatus.PENDING, OutboxStatus.PROCESSING);
        int competingClaim = repository.claim(
                "event-1", "worker-2", now, OutboxStatus.PENDING, OutboxStatus.PROCESSING);

        assertThat(firstClaim).isEqualTo(1);
        assertThat(competingClaim).isZero();
        OutboxEvent claimed = repository.findById("event-1").orElseThrow();
        assertThat(claimed.getStatus()).isEqualTo(OutboxStatus.PROCESSING);
        assertThat(claimed.getClaimedBy()).isEqualTo("worker-1");
    }

    private void persist(String id,
                         OutboxStatus status,
                         LocalDateTime createdAt,
                         LocalDateTime nextAttemptAt) {
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setAggregateType("USER");
        event.setAggregateId("1");
        event.setEventType("COMMENT_ADDED");
        event.setPayload("{}");
        event.setStatus(status);
        event.setCreatedAt(createdAt);
        event.setNextAttemptAt(nextAttemptAt);
        entityManager.persist(event);
    }
}
