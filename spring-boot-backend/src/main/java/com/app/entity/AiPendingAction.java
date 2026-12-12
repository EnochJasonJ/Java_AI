package com.app.entity;

import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(
        name = "ai_pending_actions",
        indexes = {
            @Index(
                    name = "idx_ai_pending_actions_owner_session_status",
                    columnList = "user_id, session_id, pending_status, expires_at"),
            @Index(
                    name = "idx_ai_pending_actions_status_expiry",
                    columnList = "pending_status, expires_at")
        })
public class AiPendingAction {
    public enum ResolutionStatus {
        PENDING,
        CONFIRMED,
        CANCELLED
    }

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "session_id", nullable = false, length = 36)
    private String sessionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 16)
    private TaskActionOperation operation;

    @Column(name = "task_id", length = 36)
    private String taskId;

    @Column(name = "task_title", length = 255)
    private String taskTitle;

    @Column(name = "project_id", length = 36)
    private String projectId;

    @Column(length = 255)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_status", length = 20)
    private TaskItem.Status taskStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_priority", length = 20)
    private TaskItem.Priority taskPriority;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "clear_description", nullable = false)
    private boolean clearDescription;

    @Column(name = "clear_due_date", nullable = false)
    private boolean clearDueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "pending_status", nullable = false, length = 16)
    private ResolutionStatus resolutionStatus;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected AiPendingAction() {
    }

    public AiPendingAction(
            String id,
            Long userId,
            String sessionId,
            TaskActionDto action,
            String taskTitle,
            Instant expiresAt) {
        this.id = id;
        this.userId = userId;
        this.sessionId = sessionId;
        this.operation = action.operation();
        this.taskId = action.taskId();
        this.projectId = action.projectId();
        this.taskTitle = taskTitle;
        this.title = action.title();
        this.description = action.description();
        this.taskStatus = action.status();
        this.taskPriority = action.priority();
        this.dueDate = action.dueDate();
        this.clearDescription = action.clearDescription();
        this.clearDueDate = action.clearDueDate();
        this.resolutionStatus = ResolutionStatus.PENDING;
        this.expiresAt = expiresAt;
    }

    public TaskActionDto toTaskAction() {
        return new TaskActionDto(
                operation,
                taskId,
                title,
                description,
                taskStatus,
                taskPriority,
                dueDate,
                clearDescription,
                clearDueDate,
                projectId);
    }

    public void confirm() {
        resolve(ResolutionStatus.CONFIRMED);
    }

    public void cancel() {
        resolve(ResolutionStatus.CANCELLED);
    }

    private void resolve(ResolutionStatus status) {
        this.resolutionStatus = status;
        this.resolvedAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public TaskActionOperation getOperation() {
        return operation;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public String getProjectId() {
        return projectId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TaskItem.Status getTaskStatus() {
        return taskStatus;
    }

    public TaskItem.Priority getTaskPriority() {
        return taskPriority;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public boolean isClearDescription() {
        return clearDescription;
    }

    public boolean isClearDueDate() {
        return clearDueDate;
    }

    public ResolutionStatus getResolutionStatus() {
        return resolutionStatus;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
