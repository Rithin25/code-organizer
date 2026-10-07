package com.codeorganizer.service;

import com.codeorganizer.messaging.ActivityEventType;
import com.codeorganizer.entity.OutboxEvent;
import com.codeorganizer.entity.OutboxStatus;
import com.codeorganizer.entity.Comment;
import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.Solution;
import com.codeorganizer.entity.User;
import com.codeorganizer.repository.OutboxEventRepository;
import com.codeorganizer.observability.ApplicationMetrics;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ActivityOutboxServiceTest {

    private OutboxEventRepository repository;
    private ActivityOutboxService service;
    private User recipient;
    private User actor;

    @BeforeEach
    void setUp() {
        repository = mock(OutboxEventRepository.class);
        service = new ActivityOutboxService(
                repository,
                new ObjectMapper().findAndRegisterModules(),
                new ApplicationMetrics(new SimpleMeterRegistry()));
        recipient = user(1L, "owner");
        actor = user(2L, "actor");
    }

    @Test
    void enqueue_WritesPendingEventWithStableEventIdInPayload() {
        Question question = new Question();
        question.setId(10L);
        question.setTitle("Two Sum");
        Solution solution = new Solution();
        solution.setId(20L);
        Comment comment = new Comment();
        comment.setId(30L);

        service.enqueue(recipient, actor, ActivityEventType.COMMENT_ADDED,
                question, solution, comment, null);

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(repository).save(captor.capture());
        OutboxEvent event = captor.getValue();
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getAggregateId()).isEqualTo("1");
        assertThat(event.getPayload()).contains("\"eventId\":\"" + event.getId() + "\"");
        assertThat(event.getPayload()).contains("\"eventType\":\"COMMENT_ADDED\"");
        assertThat(event.getPayload()).contains("\"questionId\":10");
        assertThat(event.getPayload()).contains("\"solutionId\":20");
        assertThat(event.getPayload()).contains("\"commentId\":30");
    }

    @Test
    void enqueue_SelfActionDoesNotWriteOutboxEvent() {
        service.enqueue(recipient, recipient, ActivityEventType.SOLUTION_UPVOTED,
                null, null, null, null);

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    private User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        return user;
    }
}
