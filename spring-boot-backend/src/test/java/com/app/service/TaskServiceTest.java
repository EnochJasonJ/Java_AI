package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import com.app.dto.GenAiDtos.TaskWriteRequest;
import com.app.entity.ProjectItem;
import com.app.entity.TaskItem;
import com.app.repository.ProjectRepository;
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

    @Mock
    private ProjectRepository projectRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listOnlyLoadsTasksForAuthenticatedAccount() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(taskRepository.findAllByUserIdOrderByDueDateAscUpdatedAtDesc(17L)).thenReturn(java.util.List.of());

        assertEquals(java.util.List.of(), new TaskService(taskRepository, projectRepository).listTasks());
        verify(taskRepository).findAllByUserIdOrderByDueDateAscUpdatedAtDesc(17L);
    }

    @Test
    void cannotDeleteAnotherUsersTask() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(taskRepository.findByIdAndUserId("private-task", 17L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new TaskService(taskRepository, projectRepository).deleteTask("private-task"));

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

        TaskService service = new TaskService(taskRepository, projectRepository);
        var created = service.createTaskFromAssistant(action);

        assertEquals("Prepare report", created.title());
        ArgumentCaptor<TaskItem> savedTask = ArgumentCaptor.forClass(TaskItem.class);
        verify(taskRepository).save(savedTask.capture());
        assertEquals(17L, savedTask.getValue().getUserId());
        assertEquals(TaskItem.Status.TODO, savedTask.getValue().getStatus());
        assertEquals(TaskItem.Priority.MEDIUM, savedTask.getValue().getPriority());
        assertEquals(LocalDate.parse("2026-12-20"), savedTask.getValue().getDueDate());
        assertNull(savedTask.getValue().getProjectId());
    }

    @Test
    void taskCanBeAssignedOnlyToAProjectOwnedByTheAuthenticatedAccount() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        ProjectItem project = new ProjectItem(17L, "Launch", null);
        when(projectRepository.findByIdAndUserId(project.getId(), 17L)).thenReturn(Optional.of(project));
        when(taskRepository.save(any(TaskItem.class))).thenAnswer(invocation -> invocation.getArgument(0));
        TaskWriteRequest request = new TaskWriteRequest(
                "Prepare report",
                null,
                TaskItem.Status.TODO,
                TaskItem.Priority.MEDIUM,
                null,
                project.getId());

        var created = new TaskService(taskRepository, projectRepository).createTask(request);

        assertEquals(project.getId(), created.projectId());
    }

    @Test
    void taskCannotBeAssignedToAnotherUsersProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(projectRepository.findByIdAndUserId("another-users-project", 17L))
                .thenReturn(Optional.empty());
        TaskWriteRequest request = new TaskWriteRequest(
                "Prepare report",
                null,
                TaskItem.Status.TODO,
                TaskItem.Priority.MEDIUM,
                null,
                "another-users-project");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new TaskService(taskRepository, projectRepository).createTask(request));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoMoreInteractions(taskRepository);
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
                LocalDate.parse("2026-12-20"),
                "project-1");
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

        var updated = new TaskService(taskRepository, projectRepository).updateTaskFromAssistant(action);

        assertEquals(TaskItem.Status.DONE.name(), updated.status());
        assertEquals("Prepare report", updated.title());
        assertEquals("Draft the report", updated.description());
        assertEquals(TaskItem.Priority.HIGH.name(), updated.priority());
        assertEquals(LocalDate.parse("2026-12-20"), updated.dueDate());
        assertEquals("project-1", updated.projectId());
    }

    @Test
    void assistantCanAssignOwnedTaskToOwnedProjectWithoutChangingOtherFields() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        TaskItem task = new TaskItem(
                17L,
                "Prepare report",
                "Draft the report",
                TaskItem.Status.IN_PROGRESS,
                TaskItem.Priority.HIGH,
                LocalDate.parse("2026-12-20"),
                null);
        ProjectItem project = new ProjectItem(17L, "Launch", null);
        when(taskRepository.findByIdAndUserId(task.getId(), 17L)).thenReturn(Optional.of(task));
        when(projectRepository.findByIdAndUserId(project.getId(), 17L)).thenReturn(Optional.of(project));
        when(taskRepository.save(task)).thenReturn(task);

        var updated = new TaskService(taskRepository, projectRepository)
                .assignTaskToProject(task.getId(), project.getId());

        assertEquals(project.getId(), updated.projectId());
        assertEquals("Prepare report", updated.title());
        assertEquals("Draft the report", updated.description());
        assertEquals(TaskItem.Status.IN_PROGRESS.name(), updated.status());
        assertEquals(TaskItem.Priority.HIGH.name(), updated.priority());
        assertEquals(LocalDate.parse("2026-12-20"), updated.dueDate());
    }

    @Test
    void assistantCannotAssignTaskToAnotherUsersProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        TaskItem task = new TaskItem(
                17L,
                "Prepare report",
                null,
                TaskItem.Status.TODO,
                TaskItem.Priority.MEDIUM,
                null,
                null);
        when(taskRepository.findByIdAndUserId(task.getId(), 17L)).thenReturn(Optional.of(task));
        when(projectRepository.findByIdAndUserId("private-project", 17L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new TaskService(taskRepository, projectRepository)
                        .assignTaskToProject(task.getId(), "private-project"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(taskRepository).findByIdAndUserId(task.getId(), 17L);
        verifyNoMoreInteractions(taskRepository);
    }

    @Test
    void assistantCannotAssignTaskToMissingProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new TaskService(taskRepository, projectRepository)
                        .assignTaskToProject("task-1", null));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verifyNoMoreInteractions(taskRepository, projectRepository);
    }
}
