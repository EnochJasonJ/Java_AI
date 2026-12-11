package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import com.app.entity.TaskItem;
import com.app.repository.TaskRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {
    @Mock
    private TaskRepository taskRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listOnlyLoadsTasksForAuthenticatedAccount() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(taskRepository.findAllByUserIdOrderByDueDateAscUpdatedAtDesc(17L)).thenReturn(java.util.List.of());

        assertEquals(java.util.List.of(), new TaskService(taskRepository).listTasks());
        verify(taskRepository).findAllByUserIdOrderByDueDateAscUpdatedAtDesc(17L);
    }

    @Test
    void cannotDeleteAnotherUsersTask() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(taskRepository.findByIdAndUserId("private-task", 17L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new TaskService(taskRepository).deleteTask("private-task"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(taskRepository).findByIdAndUserId("private-task", 17L);
        verifyNoMoreInteractions(taskRepository);
    }

    @Test
    void assistantTaskCreationUsesAuthenticatedAccountAndServerDefaults() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(taskRepository.save(any(TaskItem.class))).thenAnswer(invocation -> invocation.getArgument(0));
        TaskActionDto action = new TaskActionDto(
                TaskActionOperation.CREATE,
                null,
                "Prepare report",
                "Draft the report",
                null,
                null,
                LocalDate.parse("2026-12-20"),
                false,
                false);

        TaskService service = new TaskService(taskRepository);
        var created = service.createTaskFromAssistant(action);

        assertEquals("Prepare report", created.title());
        ArgumentCaptor<TaskItem> savedTask = ArgumentCaptor.forClass(TaskItem.class);
        verify(taskRepository).save(savedTask.capture());
        assertEquals(17L, savedTask.getValue().getUserId());
        assertEquals(TaskItem.Status.TODO, savedTask.getValue().getStatus());
        assertEquals(TaskItem.Priority.MEDIUM, savedTask.getValue().getPriority());
        assertEquals(LocalDate.parse("2026-12-20"), savedTask.getValue().getDueDate());
    }

    @Test
    void assistantUpdatePreservesUnmentionedTaskFields() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        TaskItem task = new TaskItem(
                17L,
                "Prepare report",
                "Draft the report",
                TaskItem.Status.TODO,
                TaskItem.Priority.HIGH,
                LocalDate.parse("2026-12-20"));
        when(taskRepository.findByIdAndUserId(task.getId(), 17L)).thenReturn(Optional.of(task));
        when(taskRepository.save(task)).thenReturn(task);
        TaskActionDto action = new TaskActionDto(
                TaskActionOperation.UPDATE,
                task.getId(),
                null,
                null,
                TaskItem.Status.DONE,
                null,
                null,
                false,
                false);

        var updated = new TaskService(taskRepository).updateTaskFromAssistant(action);

        assertEquals(TaskItem.Status.DONE.name(), updated.status());
        assertEquals("Prepare report", updated.title());
        assertEquals("Draft the report", updated.description());
        assertEquals(TaskItem.Priority.HIGH.name(), updated.priority());
        assertEquals(LocalDate.parse("2026-12-20"), updated.dueDate());
    }
}
