package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import com.app.dto.GenAiDtos.TaskResponse;
import com.app.entity.AiChatSession;
import com.app.entity.AiPendingAction;
import com.app.repository.AiChatMessageRepository;
import com.app.repository.AiPendingActionRepository;
import com.app.repository.AiChatSessionRepository;
import com.app.repository.TaskRepository;
import com.app.security.AiRateLimiter;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

class AiAssistantServiceTest {
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void recognizesExplicitTaskMutationsOnly() {
        assertTrue(AiAssistantService.isExplicitTaskAction(
                "Create a task called Prepare report",
                TaskActionOperation.CREATE));
        assertTrue(AiAssistantService.isExplicitTaskAction(
                "Mark Task 1 as done",
                TaskActionOperation.UPDATE));
        assertTrue(AiAssistantService.isExplicitTaskAction(
                "Delete Task 1",
                TaskActionOperation.DELETE));

        assertFalse(AiAssistantService.isExplicitTaskAction(
                "What task should I work on?",
                TaskActionOperation.CREATE));
        assertFalse(AiAssistantService.isExplicitTaskAction(
                "Please do not create a task",
                TaskActionOperation.CREATE));
        assertFalse(AiAssistantService.isExplicitTaskAction(
                "Create a task called Prepare report",
                TaskActionOperation.DELETE));
    }

    @Test
    void assistantTaskCreationReturnsPendingActionWithoutChangingTasks() {
        Long userId = 17L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));

        AiChatSessionRepository sessionRepository = mock(AiChatSessionRepository.class);
        AiChatMessageRepository messageRepository = mock(AiChatMessageRepository.class);
        AiPendingActionRepository pendingActionRepository = mock(AiPendingActionRepository.class);
        TaskRepository taskRepository = mock(TaskRepository.class);
        TaskService taskService = mock(TaskService.class);
        AiRateLimiter rateLimiter = mock(AiRateLimiter.class);
        when(sessionRepository.save(any(AiChatSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(taskRepository.findTop31ByUserIdOrderByUpdatedAtDesc(userId)).thenReturn(List.of());
        when(pendingActionRepository.save(any(AiPendingAction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RestClient.Builder clientBuilder = RestClient.builder().baseUrl("http://genai.test");
        MockRestServiceServer mockServer = MockRestServiceServer.bindTo(clientBuilder).build();
        mockServer.expect(requestTo("http://genai.test/ai/rag"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "answer": "I can create that task.",
                          "citations": [],
                          "tokensUsed": 12,
                          "taskAction": {
                            "operation": "CREATE",
                            "taskId": null,
                            "title": "Prepare report",
                            "description": null,
                            "status": null,
                            "priority": null,
                            "dueDate": null,
                            "clearDescription": false,
                            "clearDueDate": false
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        AiAssistantService service = new AiAssistantService(
                sessionRepository,
                messageRepository,
                pendingActionRepository,
                taskRepository,
                taskService,
                rateLimiter,
                clientBuilder.build(),
                new ObjectMapper());

        var response = service.chat(new ChatQueryRequest(null, "Create a task called Prepare report"));

        mockServer.verify();
        assertFalse(response.tasksChanged());
        assertEquals("CREATE", response.pendingAction().operation().name());
        assertEquals("Prepare report", response.pendingAction().title());
        assertTrue(response.answer().contains("within 15 minutes"));
        verify(pendingActionRepository).save(any(AiPendingAction.class));
        verifyNoInteractions(taskService);
    }

    @Test
    void taskMutationRunsOnlyAfterThePendingActionIsConfirmed() {
        Long userId = 17L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));

        AiChatSessionRepository sessionRepository = mock(AiChatSessionRepository.class);
        AiChatMessageRepository messageRepository = mock(AiChatMessageRepository.class);
        AiPendingActionRepository pendingActionRepository = mock(AiPendingActionRepository.class);
        TaskRepository taskRepository = mock(TaskRepository.class);
        TaskService taskService = mock(TaskService.class);
        AiRateLimiter rateLimiter = mock(AiRateLimiter.class);
        AiChatSession session = new AiChatSession("session-1", userId, "Create a task");
        AiPendingAction pendingAction = new AiPendingAction(
                "action-1",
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
                Instant.now().plus(Duration.ofMinutes(15)));
        when(pendingActionRepository.findByIdAndUserIdForUpdate("action-1", userId))
                .thenReturn(Optional.of(pendingAction));
        when(sessionRepository.findByIdAndUserId("session-1", userId)).thenReturn(Optional.of(session));
        when(taskService.createTaskFromAssistant(any(TaskActionDto.class))).thenReturn(
                new TaskResponse(
                        "task-1",
                        "Prepare report",
                        null,
                        "TODO",
                        "MEDIUM",
                        null,
                        Instant.now(),
                        Instant.now()));

        AiAssistantService service = new AiAssistantService(
                sessionRepository,
                messageRepository,
                pendingActionRepository,
                taskRepository,
                taskService,
                rateLimiter,
                RestClient.builder().build(),
                new ObjectMapper());

        var response = service.confirmTaskAction("action-1");

        assertTrue(response.tasksChanged());
        assertEquals("Created task “Prepare report”.", response.answer());
        assertEquals(AiPendingAction.ResolutionStatus.CONFIRMED, pendingAction.getResolutionStatus());
        verify(taskService).createTaskFromAssistant(any(TaskActionDto.class));
        verify(pendingActionRepository).save(pendingAction);
        var repeatedConfirmation = assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.confirmTaskAction("action-1"));
        assertEquals(org.springframework.http.HttpStatus.CONFLICT, repeatedConfirmation.getStatusCode());
        verify(taskService, times(1)).createTaskFromAssistant(any(TaskActionDto.class));
    }

    @Test
    void expiredPendingActionCannotBeConfirmed() {
        Long userId = 17L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
        AiPendingActionRepository pendingActionRepository = mock(AiPendingActionRepository.class);
        AiChatSessionRepository sessionRepository = mock(AiChatSessionRepository.class);
        TaskService taskService = mock(TaskService.class);
        AiPendingAction pendingAction = new AiPendingAction(
                "expired-action",
                userId,
                "session-1",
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
                Instant.now().minusSeconds(1));
        when(pendingActionRepository.findByIdAndUserIdForUpdate("expired-action", userId))
                .thenReturn(Optional.of(pendingAction));

        AiAssistantService service = new AiAssistantService(
                sessionRepository,
                mock(AiChatMessageRepository.class),
                pendingActionRepository,
                mock(TaskRepository.class),
                taskService,
                mock(AiRateLimiter.class),
                RestClient.builder().build(),
                new ObjectMapper());

        var exception = assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.confirmTaskAction("expired-action"));

        assertEquals(org.springframework.http.HttpStatus.GONE, exception.getStatusCode());
        verifyNoInteractions(taskService);
    }

    @Test
    void cancellingPendingActionDoesNotChangeTasks() {
        Long userId = 17L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
        AiChatSession session = new AiChatSession("session-1", userId, "Create a task");
        AiPendingAction pendingAction = new AiPendingAction(
                "cancel-action",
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
                Instant.now().plus(Duration.ofMinutes(15)));
        AiPendingActionRepository pendingActionRepository = mock(AiPendingActionRepository.class);
        AiChatSessionRepository sessionRepository = mock(AiChatSessionRepository.class);
        TaskService taskService = mock(TaskService.class);
        when(pendingActionRepository.findByIdAndUserIdForUpdate("cancel-action", userId))
                .thenReturn(Optional.of(pendingAction));
        when(sessionRepository.findByIdAndUserId("session-1", userId)).thenReturn(Optional.of(session));

        AiAssistantService service = new AiAssistantService(
                sessionRepository,
                mock(AiChatMessageRepository.class),
                pendingActionRepository,
                mock(TaskRepository.class),
                taskService,
                mock(AiRateLimiter.class),
                RestClient.builder().build(),
                new ObjectMapper());

        var response = service.cancelTaskAction("cancel-action");

        assertFalse(response.tasksChanged());
        assertEquals("Cancelled the proposed task change.", response.answer());
        assertEquals(AiPendingAction.ResolutionStatus.CANCELLED, pendingAction.getResolutionStatus());
        verifyNoInteractions(taskService);
        verify(pendingActionRepository).save(pendingAction);
    }

    @Test
    void outOfScopeQueryIsRejectedBeforeChatHistoryIsSaved() {
        Long userId = 17L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
        AiChatSessionRepository sessionRepository = mock(AiChatSessionRepository.class);
        AiChatMessageRepository messageRepository = mock(AiChatMessageRepository.class);
        AiPendingActionRepository pendingActionRepository = mock(AiPendingActionRepository.class);
        TaskRepository taskRepository = mock(TaskRepository.class);
        when(taskRepository.findTop31ByUserIdOrderByUpdatedAtDesc(userId)).thenReturn(List.of());

        RestClient.Builder clientBuilder = RestClient.builder().baseUrl("http://genai.test");
        MockRestServiceServer mockServer = MockRestServiceServer.bindTo(clientBuilder).build();
        mockServer.expect(requestTo("http://genai.test/ai/rag"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("""
                                {"detail":{"code":"QUERY_OUT_OF_SCOPE","message":"Only task-related requests are accepted."}}
                                """));

        AiAssistantService service = new AiAssistantService(
                sessionRepository,
                messageRepository,
                pendingActionRepository,
                taskRepository,
                mock(TaskService.class),
                mock(AiRateLimiter.class),
                clientBuilder.build(),
                new ObjectMapper());

        RestClientResponseException exception = assertThrows(
                RestClientResponseException.class,
                () -> service.chat(new ChatQueryRequest(null, "What's the temperature?")));

        mockServer.verify();
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY.value(), exception.getStatusCode().value());
        verifyNoInteractions(sessionRepository, messageRepository, pendingActionRepository);
    }

    @Test
    void oversizedGenAiAnswerIsRejectedBeforeItIsStored() {
        Long userId = 17L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));
        AiChatSessionRepository sessionRepository = mock(AiChatSessionRepository.class);
        AiChatMessageRepository messageRepository = mock(AiChatMessageRepository.class);
        AiPendingActionRepository pendingActionRepository = mock(AiPendingActionRepository.class);
        TaskRepository taskRepository = mock(TaskRepository.class);
        when(sessionRepository.save(any(AiChatSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(taskRepository.findTop31ByUserIdOrderByUpdatedAtDesc(userId)).thenReturn(List.of());

        RestClient.Builder clientBuilder = RestClient.builder().baseUrl("http://genai.test");
        MockRestServiceServer mockServer = MockRestServiceServer.bindTo(clientBuilder).build();
        String responseBody = """
                {"answer":"%s","citations":[],"tokensUsed":1,"taskAction":{"operation":"NONE"}}
                """.formatted("x".repeat(6001));
        mockServer.expect(requestTo("http://genai.test/ai/rag"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(responseBody, MediaType.APPLICATION_JSON));

        AiAssistantService service = new AiAssistantService(
                sessionRepository,
                messageRepository,
                pendingActionRepository,
                taskRepository,
                mock(TaskService.class),
                mock(AiRateLimiter.class),
                clientBuilder.build(),
                new ObjectMapper());

        var exception = assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.chat(new ChatQueryRequest(null, "What should I prioritize?")));

        mockServer.verify();
        assertEquals(org.springframework.http.HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        verifyNoInteractions(pendingActionRepository);
    }
}
