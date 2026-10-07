package com.codeorganizer.service;

import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.OutboxEvent;
import com.codeorganizer.entity.OutboxStatus;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.exception.BusinessException;
import com.codeorganizer.messaging.ActivityEventType;
import com.codeorganizer.messaging.UserActivityEvent;
import com.codeorganizer.observability.ApplicationMetrics;
import com.codeorganizer.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class ActivityOutboxService {

    private static final Logger log = LoggerFactory.getLogger(ActivityOutboxService.class);

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationMetrics metrics;

    public ActivityOutboxService(OutboxEventRepository outboxEventRepository,
                                 ObjectMapper objectMapper,
                                 ApplicationMetrics metrics) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
        this.metrics = metrics;
    }

    @Transactional
    public void enqueue(User targetUser,
                        User actor,
                        ActivityEventType eventType,
                        Question question,
                        Solution solution,
                        Comment comment,
                        Comment parentComment) {
        if (targetUser == null || targetUser.getId() == null || actor == null || actor.getId() == null) {
            throw new BusinessException("Persisted activity target user and actor are required");
        }
        if (eventType == null) {
            throw new BusinessException("Activity event type is required");
        }
        if (targetUser.getId().equals(actor.getId())) {
            return;
        }

        String eventId = UUID.randomUUID().toString();
        LocalDateTime now = LocalDateTime.now();
        UserActivityEvent activityEvent = new UserActivityEvent(
                UserActivityEvent.CURRENT_SCHEMA_VERSION,
                eventId,
                eventType,
                actor.getId(),
                targetUser.getId(),
                idOf(question),
                idOf(solution),
                idOf(comment),
                idOf(parentComment),
                question == null ? null : question.getTitle(),
                now,
                MDC.get("correlationId"));

        OutboxEvent outboxEvent = new OutboxEvent();
        outboxEvent.setId(eventId);
        outboxEvent.setAggregateType("USER_ACTIVITY");
        outboxEvent.setAggregateId(targetUser.getId().toString());
        outboxEvent.setEventType(eventType.name());
        outboxEvent.setPayload(serialize(activityEvent));
        outboxEvent.setStatus(OutboxStatus.PENDING);
        outboxEvent.setCreatedAt(now);
        outboxEvent.setNextAttemptAt(now);
        outboxEventRepository.save(outboxEvent);
        metrics.outboxCreated();
        log.info("activity outbox event created eventType={} targetUserId={} actorId={}",
                eventType, targetUser.getId(), actor.getId());
    }

    private Long idOf(Question question) {
        return question == null ? null : question.getId();
    }

    private Long idOf(Solution solution) {
        return solution == null ? null : solution.getId();
    }

    private Long idOf(Comment comment) {
        return comment == null ? null : comment.getId();
    }

    private String serialize(UserActivityEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException ex) {
            throw new BusinessException("Could not serialize user activity event", ex);
        }
    }
}
