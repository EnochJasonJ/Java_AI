package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import com.app.dto.GenAiDtos.TaskResponse;
import com.app.entity.AiChatSession;
import com.app.repository.AiChatMessageRepository;
import com.app.repository.AiChatSessionRepository;
import com.app.repository.TaskRepository;
import com.app.security.AiRateLimiter;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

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
    void successfulAssistantTaskCreationMarksTasksAsChanged() {
        Long userId = 17L;
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, List.of()));

        AiChatSessionRepository sessionRepository = mock(AiChatSessionRepository.class);
        AiChatMessageRepository messageRepository = mock(AiChatMessageRepository.class);
        TaskRepository taskRepository = mock(TaskRepository.class);
        TaskService taskService = mock(TaskService.class);
        AiRateLimiter rateLimiter = mock(AiRateLimiter.class);
        when(sessionRepository.save(any(AiChatSession.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(taskRepository.findTop31ByUserIdOrderByUpdatedAtDesc(userId)).thenReturn(List.of());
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
                taskRepository,
                taskService,
                rateLimiter,
                clientBuilder.build(),
                new ObjectMapper());

        var response = service.chat(new ChatQueryRequest(null, "Create a task called Prepare report"));

        mockServer.verify();
        assertTrue(response.tasksChanged());
        assertEquals("Created task “Prepare report”.", response.answer());
        verify(taskService).createTaskFromAssistant(any(TaskActionDto.class));
    }
}
