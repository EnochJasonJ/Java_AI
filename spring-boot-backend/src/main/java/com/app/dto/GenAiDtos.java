package com.app.dto;

import com.app.entity.TaskItem;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class GenAiDtos {
    private GenAiDtos() {
    }

    public record PythonRagRequest(
            String sessionId,
            String query,
            Long userId,
            List<TaskContextDto> tasks,
            boolean tasksTruncated,
            List<ProjectContextDto> projects,
            boolean projectsTruncated) {
    }

    public record TaskContextDto(
            String id,
            String title,
            String description,
            String status,
            String priority,
            String dueDate,
            String projectRef,
            String projectName) {
    }

    public record ProjectContextDto(String id, String projectRef, String name, String description) {
    }

    public record CitationDto(String source, String snippet) {
    }

    public record PythonRagResponse(
            String answer,
            List<CitationDto> citations,
            Integer tokensUsed,
            TaskActionDto taskAction) {
    }

    public enum TaskActionOperation {
        NONE,
        CREATE,
        UPDATE,
        DELETE,
        CREATE_PROJECT,
        ASSIGN_PROJECT,
        DELETE_PROJECT
    }

    public record TaskActionDto(
            TaskActionOperation operation,
            String taskId,
            String title,
            String description,
            TaskItem.Status status,
            TaskItem.Priority priority,
            LocalDate dueDate,
            boolean clearDescription,
            boolean clearDueDate,
            String projectId) {
        public TaskActionDto(
                TaskActionOperation operation,
                String taskId,
                String title,
                String description,
                TaskItem.Status status,
                TaskItem.Priority priority,
                LocalDate dueDate,
                boolean clearDescription,
                boolean clearDueDate) {
            this(
                    operation,
                    taskId,
                    title,
                    description,
                    status,
                    priority,
                    dueDate,
                    clearDescription,
                    clearDueDate,
                    null);
        }
    }

    public record ChatQueryRequest(String sessionId, @NotBlank @Size(max = 4000) String query) {
    }

    public record ChatQueryResponse(
            String sessionId,
            String answer,
            List<CitationDto> citations,
            Integer tokensUsed,
            boolean tasksChanged,
            PendingTaskActionDto pendingAction) {
    }

    public record PendingTaskActionDto(
            String id,
            TaskActionOperation operation,
            String taskTitle,
            String title,
            String description,
            TaskItem.Status status,
            TaskItem.Priority priority,
            LocalDate dueDate,
            boolean clearDescription,
            boolean clearDueDate,
            String projectId,
            Instant expiresAt) {
    }

    public record ChatActionResolutionResponse(String answer, boolean tasksChanged, boolean projectsChanged) {
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 12, max = 72) String password) {
        public RegisterRequest {
            if (email != null) {
                email = email.strip();
            }
        }
    }

    public record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 72) String password) {
        public LoginRequest {
            if (email != null) {
                email = email.strip();
            }
        }
    }

    public record AuthResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            Long userId,
            String email) {
    }

    public record UserProfileResponse(Long userId, String email) {
    }

    public record ChatSessionSummary(String sessionId, String title, Instant updatedAt) {
    }

    public record ChatMessageDto(
            Long id,
            String role,
            String content,
            List<CitationDto> citations,
            Integer tokensUsed,
            Instant createdAt) {
    }

    public record ChatHistoryResponse(
            String sessionId,
            String title,
            List<ChatMessageDto> messages,
            List<PendingTaskActionDto> pendingActions) {
    }

    public record TaskWriteRequest(
            @NotBlank @Size(max = 255) String title,
            @Size(max = 5000) String description,
            @NotNull TaskItem.Status status,
            @NotNull TaskItem.Priority priority,
            LocalDate dueDate,
            @Size(max = 36) String projectId) {
        public TaskWriteRequest {
            if (title != null) {
                title = title.strip();
            }
            if (description != null) {
                description = description.strip();
            }
        }
    }

    public record ProjectWriteRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 2000) String description) {
        public ProjectWriteRequest {
            if (name != null) {
                name = name.strip();
            }
            if (description != null) {
                description = description.strip();
            }
        }
    }

    public record ProjectResponse(
            String id,
            String name,
            String description,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record TaskResponse(
            String id,
            String title,
            String description,
            String status,
            String priority,
            LocalDate dueDate,
            String projectId,
            Instant createdAt,
            Instant updatedAt) {
    }

    public record NoteWriteRequest(
            @NotBlank @Size(max = 255) String title,
            @Size(max = 100000) String content,
            @Size(max = 36) String taskId,
            @Size(max = 36) String projectId) {
        public NoteWriteRequest {
            if (title != null) {
                title = title.strip();
            }
            if (content == null) {
                content = "";
            }
            if (taskId != null) {
                taskId = taskId.strip();
                if (taskId.isBlank()) taskId = null;
            }
            if (projectId != null) {
                projectId = projectId.strip();
                if (projectId.isBlank()) projectId = null;
            }
        }
    }

    public record NoteResponse(
            String id,
            String title,
            String content,
            String taskId,
            String projectId,
            Instant createdAt,
            Instant updatedAt) {
    }
}
