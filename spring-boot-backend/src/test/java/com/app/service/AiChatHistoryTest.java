package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.app.repository.AiChatMessageRepository;
import com.app.repository.AiPendingActionRepository;
import com.app.repository.AiChatSessionRepository;
import com.app.repository.TaskRepository;
import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import com.app.entity.AiChatSession;
import com.app.entity.AiPendingAction;
import com.app.security.AiRateLimiter;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AiChatHistoryTest {
    @Mock
    private AiChatSessionRepository sessionRepository;

    @Mock
    private AiChatMessageRepository messageRepository;

    @Mock
    private AiPendingActionRepository pendingActionRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskService taskService;

    @Mock
    private ProjectService projectService;

    @Mock
    private AiRateLimiter aiRateLimiter;

    @Mock
    private RestClient genAiRestClient;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anotherUsersSessionIsNotExposedByHistoryEndpointService() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(202L, null, java.util.List.of()));
        when(sessionRepository.findByIdAndUserId("private-session", 202L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> createService().getHistory("private-session"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(sessionRepository).findByIdAndUserId("private-session", 202L);
        verifyNoInteractions(messageRepository);
    }

    @Test
    void ownedSessionHistoryRestoresUnexpiredPendingActions() {
        Long userId = 202L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, java.util.List.of()));
        AiChatSession session = new AiChatSession("owned-session", userId, "A saved chat");
        AiPendingAction action = new AiPendingAction(
                "pending-1",
                userId,
                session.getId(),
                new TaskActionDto(
                        TaskActionOperation.CREATE,
                        null,
                        "Prepare report",
                        null,
                        null,
                        null,
                        null,
                        false,
                        false),
                null,
                Instant.now().plusSeconds(300));
        when(sessionRepository.findByIdAndUserId("owned-session", userId))
                .thenReturn(Optional.of(session));
        when(messageRepository.findAllBySessionIdOrderByCreatedAtAscIdAsc("owned-session"))
                .thenReturn(java.util.List.of());
        when(pendingActionRepository
                        .findAllBySessionIdAndUserIdAndResolutionStatusAndExpiresAtAfterOrderByCreatedAtAsc(
                                org.mockito.ArgumentMatchers.eq("owned-session"),
                                org.mockito.ArgumentMatchers.eq(userId),
                                org.mockito.ArgumentMatchers.eq(AiPendingAction.ResolutionStatus.PENDING),
                                org.mockito.ArgumentMatchers.any(Instant.class)))
                .thenReturn(java.util.List.of(action));

        var history = createService().getHistory("owned-session");

        assertEquals(1, history.pendingActions().size());
        assertEquals("pending-1", history.pendingActions().get(0).id());
        assertTrue(history.pendingActions().get(0).expiresAt().isAfter(Instant.now()));
    }

    private AiAssistantService createService() {
        return new AiAssistantService(
                sessionRepository,
                messageRepository,
                pendingActionRepository,
                taskRepository,
                taskService,
                projectService,
                aiRateLimiter,
                genAiRestClient,
                new ObjectMapper());
    }
}
