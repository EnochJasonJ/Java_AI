package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.app.dto.GenAiDtos.ProjectWriteRequest;
import com.app.entity.ProjectItem;
import com.app.repository.ProjectRepository;
import com.app.repository.TaskRepository;
import com.app.entity.TaskItem;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {
    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private TaskRepository taskRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsProjectForAuthenticatedAccount() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, List.of()));
        when(projectRepository.save(any(ProjectItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var created = new ProjectService(projectRepository, taskRepository).createProject(
                new ProjectWriteRequest("  Launch  ", "  Prepare release  "));

        assertEquals("Launch", created.name());
        assertEquals("Prepare release", created.description());
    }

    @Test
    void cannotDeleteAnotherUsersProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, List.of()));
        when(projectRepository.findByIdAndUserId("private-project", 17L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new ProjectService(projectRepository, taskRepository).deleteProject("private-project"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void deletesOnlyAnOwnedProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, List.of()));
        ProjectItem project = new ProjectItem(17L, "Launch", null);
        when(projectRepository.findByIdAndUserId(project.getId(), 17L)).thenReturn(Optional.of(project));

        new ProjectService(projectRepository, taskRepository).deleteProject(project.getId());

        verify(projectRepository).delete(project);
    }

    @Test
    void deletesAssignedTasksAndTheOwnedProjectTogether() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, List.of()));
        ProjectItem project = new ProjectItem(17L, "Launch", null);
        TaskItem task = new TaskItem(
                17L,
                "Prepare report",
                null,
                TaskItem.Status.TODO,
                TaskItem.Priority.MEDIUM,
                LocalDate.parse("2026-12-20"),
                project.getId());
        when(projectRepository.findByIdAndUserId(project.getId(), 17L)).thenReturn(Optional.of(project));
        when(taskRepository.findAllByProjectIdAndUserId(project.getId(), 17L))
                .thenReturn(List.of(task));

        int deletedTasks = new ProjectService(projectRepository, taskRepository)
                .deleteProjectAndTasks(project.getId());

        assertEquals(1, deletedTasks);
        verify(taskRepository).deleteAll(List.of(task));
        verify(projectRepository).delete(project);
    }
}
