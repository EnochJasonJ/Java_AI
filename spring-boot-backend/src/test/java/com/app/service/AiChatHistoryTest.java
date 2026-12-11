package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.app.repository.AiChatMessageRepository;
import com.app.repository.AiChatSessionRepository;
import com.app.repository.TaskRepository;
import com.app.security.AiRateLimiter;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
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
    private TaskRepository taskRepository;

    @Mock
    private TaskService taskService;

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

    private AiAssistantService createService() {
        return new AiAssistantService(
                sessionRepository,
                messageRepository,
                taskRepository,
                taskService,
                aiRateLimiter,
                genAiRestClient,
                new ObjectMapper());
    }
}
