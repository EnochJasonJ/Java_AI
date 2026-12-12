package com.app.service;

import com.app.dto.GenAiDtos.TaskResponse;
import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskWriteRequest;
import com.app.entity.ProjectItem;
import com.app.entity.TaskItem;
import com.app.repository.ProjectRepository;
import com.app.repository.TaskRepository;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TaskService {
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    public TaskService(TaskRepository taskRepository, ProjectRepository projectRepository) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> listTasks() {
        return taskRepository.findAllByUserIdOrderByDueDateAscUpdatedAtDesc(authenticatedUserId()).stream()
                .map(TaskService::toResponse)
                .toList();
    }

    @Transactional
    public TaskResponse createTask(TaskWriteRequest request) {
        Long userId = authenticatedUserId();
        TaskItem task = new TaskItem(
                userId,
                request.title(),
                request.description(),
                request.status(),
                request.priority(),
                request.dueDate(),
                resolveProjectId(request.projectId(), userId));
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse createTaskFromAssistant(TaskActionDto action) {
        String title = requireAssistantTitle(action.title());
        String description = validateAssistantDescription(action.description());
        TaskItem task = new TaskItem(
                authenticatedUserId(),
                title,
                description,
                action.status() == null ? TaskItem.Status.TODO : action.status(),
                action.priority() == null ? TaskItem.Priority.MEDIUM : action.priority(),
                action.dueDate(),
                null);
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse updateTaskFromAssistant(TaskActionDto action) {
        TaskItem task = findOwnedTask(action.taskId());
        String title = action.title() == null ? task.getTitle() : requireAssistantTitle(action.title());
        String description = action.clearDescription()
                ? null
                : action.description() == null
                        ? task.getDescription()
                        : validateAssistantDescription(action.description());
        TaskItem.Status taskStatus = action.status() == null ? task.getStatus() : action.status();
        TaskItem.Priority priority = action.priority() == null ? task.getPriority() : action.priority();
        LocalDate dueDate = action.clearDueDate()
                ? null
                : action.dueDate() == null ? task.getDueDate() : action.dueDate();

        task.update(title, description, taskStatus, priority, dueDate, task.getProjectId());
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse assignTaskToProject(String taskId, String projectId) {
        Long userId = authenticatedUserId();
        if (projectId == null || projectId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found.");
        }
        TaskItem task = findOwnedTask(taskId);
        task.update(
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                resolveProjectId(projectId, userId));
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse deleteTaskFromAssistant(String taskId) {
        TaskItem task = findOwnedTask(taskId);
        TaskResponse deletedTask = toResponse(task);
        taskRepository.delete(task);
        return deletedTask;
    }

    @Transactional
    public TaskResponse updateTask(String taskId, TaskWriteRequest request) {
        Long userId = authenticatedUserId();
        TaskItem task = findOwnedTask(taskId);
        task.update(
                request.title(),
                request.description(),
                request.status(),
                request.priority(),
                request.dueDate(),
                resolveProjectId(request.projectId(), userId));
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public void deleteTask(String taskId) {
        taskRepository.delete(findOwnedTask(taskId));
    }

    private TaskItem findOwnedTask(String taskId) {
        return taskRepository.findByIdAndUserId(taskId, authenticatedUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found."));
    }

    private String resolveProjectId(String projectId, Long userId) {
        if (projectId == null || projectId.isBlank()) {
            return null;
        }
        ProjectItem project = projectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        return project.getId();
    }

    private Long authenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is unavailable.");
        }
        return userId;
    }

    private String requireAssistantTitle(String title) {
        if (title == null || title.isBlank() || title.length() > 255) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "GenAI did not provide a valid task title.");
        }
        return title.strip();
    }

    private String validateAssistantDescription(String description) {
        if (description != null && description.length() > 5000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "GenAI provided a task description that is too long.");
        }
        return description == null ? null : description.strip();
    }

    private static TaskResponse toResponse(TaskItem task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus().name(),
                task.getPriority().name(),
                task.getDueDate(),
                task.getProjectId(),
                task.getCreatedAt(),
                task.getUpdatedAt());
    }
}
