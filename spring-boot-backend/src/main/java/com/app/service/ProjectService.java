package com.app.service;

import com.app.dto.GenAiDtos.ProjectResponse;
import com.app.dto.GenAiDtos.ProjectWriteRequest;
import com.app.entity.ProjectItem;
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
public class ProjectService {
    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;

    public ProjectService(ProjectRepository projectRepository, TaskRepository taskRepository) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> listProjects() {
        return projectRepository.findAllByUserIdOrderByUpdatedAtDesc(authenticatedUserId()).stream()
                .map(ProjectService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> listProjectsForAssistant() {
        return projectRepository.findTop31ByUserIdOrderByUpdatedAtDesc(authenticatedUserId()).stream()
                .map(ProjectService::toResponse)
                .toList();
    }

    @Transactional
    public ProjectResponse createProject(ProjectWriteRequest request) {
        ProjectItem project = new ProjectItem(
                authenticatedUserId(),
                request.name(),
                request.description());
        return toResponse(projectRepository.save(project));
    }

    @Transactional
    public ProjectResponse updateProject(String projectId, ProjectWriteRequest request) {
        ProjectItem project = findOwnedProject(projectId);
        project.update(request.name(), request.description());
        return toResponse(projectRepository.save(project));
    }

    @Transactional
    public void deleteProject(String projectId) {
        projectRepository.delete(findOwnedProject(projectId));
    }

    @Transactional
    public int deleteProjectAndTasks(String projectId) {
        Long userId = authenticatedUserId();
        ProjectItem project = findOwnedProject(projectId);
        var assignedTasks = taskRepository.findAllByProjectIdAndUserId(projectId, userId);
        taskRepository.deleteAll(assignedTasks);
        projectRepository.delete(project);
        return assignedTasks.size();
    }

    private ProjectItem findOwnedProject(String projectId) {
        return projectRepository.findByIdAndUserId(projectId, authenticatedUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
    }

    private Long authenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is unavailable.");
        }
        return userId;
    }

    private static ProjectResponse toResponse(ProjectItem project) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getCreatedAt(),
                project.getUpdatedAt());
    }
}
