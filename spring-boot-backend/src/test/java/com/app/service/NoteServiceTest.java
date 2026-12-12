package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.app.dto.GenAiDtos.NoteWriteRequest;
import com.app.entity.NoteItem;
import com.app.entity.ProjectItem;
import com.app.entity.TaskItem;
import com.app.repository.NoteRepository;
import com.app.repository.ProjectRepository;
import com.app.repository.TaskRepository;
import java.time.LocalDate;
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
class NoteServiceTest {
    @Mock
    private NoteRepository noteRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectRepository projectRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createsUnassignedNoteForAuthenticatedAccount() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(noteRepository.save(any(NoteItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var created = new NoteService(noteRepository, taskRepository, projectRepository).createNote(
                new NoteWriteRequest("Meeting notes", "# Agenda\n- Review", null, null));

        assertEquals("Meeting notes", created.title());
        assertEquals("# Agenda\n- Review", created.content());
        assertNull(created.taskId());
        assertNull(created.projectId());
    }

    @Test
    void createsTaskLinkedNoteOnlyForOwnedTask() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        TaskItem task = new TaskItem(
                17L,
                "Prepare report",
                null,
                TaskItem.Status.TODO,
                TaskItem.Priority.MEDIUM,
                LocalDate.parse("2026-12-20"),
                null);
        when(taskRepository.findByIdAndUserId(task.getId(), 17L)).thenReturn(Optional.of(task));
        when(noteRepository.save(any(NoteItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var created = new NoteService(noteRepository, taskRepository, projectRepository).createNote(
                new NoteWriteRequest("Task research", "## Findings", task.getId(), null));

        assertEquals(task.getId(), created.taskId());
        assertNull(created.projectId());
    }

    @Test
    void createsProjectLinkedNoteOnlyForOwnedProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        ProjectItem project = new ProjectItem(17L, "Launch", null);
        when(projectRepository.findByIdAndUserId(project.getId(), 17L))
                .thenReturn(Optional.of(project));
        when(noteRepository.save(any(NoteItem.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var created = new NoteService(noteRepository, taskRepository, projectRepository).createNote(
                new NoteWriteRequest("Launch brief", "### Scope", null, project.getId()));

        assertEquals(project.getId(), created.projectId());
        assertNull(created.taskId());
    }

    @Test
    void rejectsNoteLinkedToBothTaskAndProject() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new NoteService(noteRepository, taskRepository, projectRepository).createNote(
                        new NoteWriteRequest("Invalid", "Content", "task-1", "project-1")));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void cannotUpdateAnotherUsersNote() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(17L, null, java.util.List.of()));
        when(noteRepository.findByIdAndUserId("private-note", 17L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new NoteService(noteRepository, taskRepository, projectRepository).updateNote(
                        "private-note",
                        new NoteWriteRequest("Private", "Content", null, null)));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(noteRepository).findByIdAndUserId("private-note", 17L);
    }
}
