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
            boolean tasksTruncated) {
    }

    public record TaskContextDto(
            String id,
            String title,
            String description,
            String status,
            String priority,
            String dueDate) {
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
        DELETE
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
            boolean clearDueDate) {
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
            Instant expiresAt) {
    }

    public record ChatActionResolutionResponse(String answer, boolean tasksChanged) {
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
            LocalDate dueDate) {
        public TaskWriteRequest {
            if (title != null) {
                title = title.strip();
            }
            if (description != null) {
                description = description.strip();
            }
        }
    }

    public record TaskResponse(
            String id,
            String title,
            String description,
            String status,
            String priority,
            LocalDate dueDate,
            Instant createdAt,
            Instant updatedAt) {
    }
}
