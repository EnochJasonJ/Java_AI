package com.app.service;

import com.app.dto.GenAiDtos.NoteResponse;
import com.app.dto.GenAiDtos.NoteWriteRequest;
import com.app.entity.NoteItem;
import com.app.repository.NoteRepository;
import com.app.repository.ProjectRepository;
import com.app.repository.TaskRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NoteService {
    private final NoteRepository noteRepository;
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    public NoteService(
            NoteRepository noteRepository,
            TaskRepository taskRepository,
            ProjectRepository projectRepository) {
        this.noteRepository = noteRepository;
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> listNotes() {
        Long userId = authenticatedUserId();
        return noteRepository.findAllByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(NoteService::toResponse)
                .toList();
    }

    @Transactional
    public NoteResponse createNote(NoteWriteRequest request) {
        Long userId = authenticatedUserId();
        validateLink(request.taskId(), request.projectId(), userId);
        NoteItem note = new NoteItem(
                userId,
                request.title(),
                request.content(),
                request.taskId(),
                request.projectId());
        return toResponse(noteRepository.save(note));
    }

    @Transactional
    public NoteResponse updateNote(String noteId, NoteWriteRequest request) {
        Long userId = authenticatedUserId();
        NoteItem note = findOwnedNote(noteId, userId);
        validateLink(request.taskId(), request.projectId(), userId);
        note.update(request.title(), request.content(), request.taskId(), request.projectId());
        return toResponse(noteRepository.save(note));
    }

    @Transactional
    public void deleteNote(String noteId) {
        noteRepository.delete(findOwnedNote(noteId, authenticatedUserId()));
    }

    private void validateLink(String taskId, String projectId, Long userId) {
        if (taskId != null && projectId != null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A note can be linked to a task or a project, not both.");
        }
        if (taskId != null
                && taskRepository.findByIdAndUserId(taskId, userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found.");
        }
        if (projectId != null
                && projectRepository.findByIdAndUserId(projectId, userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found.");
        }
    }

    private NoteItem findOwnedNote(String noteId, Long userId) {
        return noteRepository.findByIdAndUserId(noteId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Note not found."));
    }

    private Long authenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is unavailable.");
        }
        return userId;
    }

    private static NoteResponse toResponse(NoteItem note) {
        return new NoteResponse(
                note.getId(),
                note.getTitle(),
                note.getContent(),
                note.getTaskId(),
                note.getProjectId(),
                note.getCreatedAt(),
                note.getUpdatedAt());
    }
}
