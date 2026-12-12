package com.app.service;

import com.app.dto.GenAiDtos.ChatActionResolutionResponse;
import com.app.dto.GenAiDtos.ChatHistoryResponse;
import com.app.dto.GenAiDtos.ChatMessageDto;
import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.ChatQueryResponse;
import com.app.dto.GenAiDtos.ChatSessionSummary;
import com.app.dto.GenAiDtos.CitationDto;
import com.app.dto.GenAiDtos.PendingTaskActionDto;
import com.app.dto.GenAiDtos.ProjectContextDto;
import com.app.dto.GenAiDtos.ProjectResponse;
import com.app.dto.GenAiDtos.ProjectWriteRequest;
import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import com.app.dto.GenAiDtos.PythonRagRequest;
import com.app.dto.GenAiDtos.PythonRagResponse;
import com.app.dto.GenAiDtos.TaskContextDto;
import com.app.dto.GenAiDtos.TaskResponse;
import com.app.entity.AiChatMessage;
import com.app.entity.AiChatSession;
import com.app.entity.AiPendingAction;
import com.app.entity.AiPendingAction.ResolutionStatus;
import com.app.entity.TaskItem;
import com.app.repository.AiChatSessionRepository;
import com.app.repository.AiChatMessageRepository;
import com.app.repository.AiPendingActionRepository;
import com.app.repository.TaskRepository;
import com.app.security.AiRateLimiter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiAssistantService {
    private static final int MAX_RESPONSE_CHARACTERS = 6000;
    private static final int MAX_CITATIONS = 30;
    private static final Pattern TASK_COMMAND_START = Pattern.compile(
            "(?:^|[.!?]\\s+)\\s*(?:(?:please|can you|could you|would you|will you|i want to|i need you to)\\s+)*"
                    + "(create|add|make|schedule|update|edit|change|rename|set|move|map|assign|link|"
                    + "reschedule|mark|complete|finish|delete|remove)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TASK_REFERENCE = Pattern.compile(
            "\\b(?:task|tasks|todo|to-do)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PROJECT_REFERENCE = Pattern.compile("\\bprojects?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROJECT_ASSIGNMENT_COMMAND = Pattern.compile(
            "\\b(?:assign|map|move|add|put|link)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PROJECT_DELETION_COMMAND = Pattern.compile(
            "\\b(?:delete|remove|archive)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern PROJECT_NAME = Pattern.compile(
            "\\bprojects?\\s+(?:called|named)\\s+(.+?)(?=\\s+and\\s+(?:assign|map|move)\\b|[.!?]|$)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TASK_PRONOUN = Pattern.compile(
            "\\b(?:it|that one|this one)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Duration PENDING_ACTION_LIFETIME = Duration.ofMinutes(15);

    private final AiChatSessionRepository sessionRepository;
    private final AiChatMessageRepository messageRepository;
    private final AiPendingActionRepository pendingActionRepository;
    private final TaskRepository taskRepository;
    private final TaskService taskService;
    private final ProjectService projectService;
    private final AiRateLimiter aiRateLimiter;
    private final RestClient genAiRestClient;
    private final ObjectMapper objectMapper;

    public AiAssistantService(
            AiChatSessionRepository sessionRepository,
            AiChatMessageRepository messageRepository,
            AiPendingActionRepository pendingActionRepository,
            TaskRepository taskRepository,
            TaskService taskService,
            ProjectService projectService,
            AiRateLimiter aiRateLimiter,
            RestClient genAiRestClient,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.pendingActionRepository = pendingActionRepository;
        this.taskRepository = taskRepository;
        this.taskService = taskService;
        this.projectService = projectService;
        this.aiRateLimiter = aiRateLimiter;
        this.genAiRestClient = genAiRestClient;
        this.objectMapper = objectMapper;
    }

    public ChatQueryResponse chat(ChatQueryRequest request) {
        Long userId = authenticatedUserId();
        aiRateLimiter.checkRateLimit(userId);

        AiChatSession session;
        if (request.sessionId() == null || request.sessionId().isBlank()) {
            String id = UUID.randomUUID().toString();
            session = new AiChatSession(id, userId, createTitle(request.query()));
        } else {
            session = sessionRepository.findByIdAndUserId(request.sessionId(), userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat session not found."));
        }

        List<TaskItem> recentTasks = taskRepository
                .findTop31ByUserIdOrderByUpdatedAtDesc(userId);
        boolean tasksTruncated = recentTasks.size() > 30;
        List<TaskItem> availableTasks = recentTasks.stream()
                .limit(30)
                .toList();
        List<ProjectResponse> recentProjects = projectService.listProjectsForAssistant();
        boolean projectsTruncated = recentProjects.size() > 30;
        List<ProjectResponse> availableProjects = recentProjects.stream()
                .limit(30)
                .toList();
        Map<String, String> projectRefsById = new HashMap<>();
        Map<String, String> projectNamesById = new HashMap<>();
        List<ProjectContextDto> projects = new ArrayList<>();
        for (int index = 0; index < availableProjects.size(); index++) {
            ProjectResponse project = availableProjects.get(index);
            String projectRef = "project-" + (index + 1);
            projectRefsById.put(project.id(), projectRef);
            projectNamesById.put(project.id(), project.name());
            String description = project.description();
            if (description != null && description.length() > 2000) {
                description = description.substring(0, 2000);
            }
            projects.add(new ProjectContextDto(project.id(), projectRef, project.name(), description));
        }
        List<TaskContextDto> tasks = availableTasks.stream()
                .map(task -> toTaskContext(task, projectRefsById, projectNamesById))
                .toList();
        PythonRagResponse response = genAiRestClient.post()
                .uri("/ai/rag")
                .body(new PythonRagRequest(
                        session.getId(),
                        request.query(),
                        userId,
                        tasks,
                        tasksTruncated,
                        projects,
                        projectsTruncated))
                .retrieve()
                .body(PythonRagResponse.class);
        validateGenAiResponse(response);

        if (request.sessionId() == null || request.sessionId().isBlank()) {
            sessionRepository.save(session);
        } else {
            session.touch();
            sessionRepository.save(session);
        }
        messageRepository.save(new AiChatMessage(
                session.getId(), AiChatMessage.Role.USER, request.query(), null, 0));

        List<CitationDto> citations = response.citations() == null ? List.of() : response.citations();
        String answer = response.answer();
        ActionResult actionResult = proposeExplicitProjectAction(
                request.query(),
                availableTasks,
                availableProjects,
                citations,
                session.getId(),
                userId);
        if (actionResult == null) {
            actionResult = proposeTaskAction(
                    response.taskAction(),
                    request.query(),
                    availableTasks,
                    availableProjects,
                    citations,
                    session.getId(),
                    userId);
        }
        if (actionResult != null) {
            answer = actionResult.answer();
            if (actionResult.citations() != null) {
                citations = actionResult.citations();
            }
        }
        int tokensUsed = response.tokensUsed() == null ? 0 : response.tokensUsed();
        messageRepository.save(new AiChatMessage(
                session.getId(),
                AiChatMessage.Role.ASSISTANT,
                answer,
                serializeCitations(citations),
                tokensUsed));

        return new ChatQueryResponse(
                session.getId(),
                answer,
                citations,
                tokensUsed,
                false,
                actionResult == null ? null : actionResult.pendingAction());
    }

    private void validateGenAiResponse(PythonRagResponse response) {
        if (response == null
                || response.answer() == null
                || response.answer().isBlank()
                || response.answer().length() > MAX_RESPONSE_CHARACTERS) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GenAI service returned an invalid answer.");
        }
        if ((response.tokensUsed() != null
                        && (response.tokensUsed() < 0 || response.tokensUsed() > 100_000))
                || (response.citations() != null
                        && (response.citations().size() > MAX_CITATIONS
                                || response.citations().stream().anyMatch(citation ->
                                        citation == null
                                                || citation.source() == null
                                                || citation.source().length() > 50
                                                || citation.snippet() == null
                                                || citation.snippet().length() > 1000)))) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GenAI service returned invalid response data.");
        }
        TaskActionDto action = response.taskAction();
        if (action == null) {
            return;
        }
        boolean invalidProjectProposal = action.operation() == TaskActionOperation.CREATE_PROJECT
                && (action.title() == null
                        || action.title().isBlank()
                        || action.title().length() > 120
                        || (action.description() != null && action.description().length() > 2000));
        if ((action.taskId() != null && action.taskId().length() > 36)
                || (action.projectId() != null && action.projectId().length() > 36)
                || (action.title() != null && action.title().length() > 255)
                || (action.description() != null && action.description().length() > 5000)
                || invalidProjectProposal) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GenAI service returned an invalid task proposal.");
        }
    }

    @Transactional(readOnly = true)
    public List<ChatSessionSummary> listSessions() {
        Long userId = authenticatedUserId();
        return sessionRepository.findAllByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(session -> new ChatSessionSummary(
                        session.getId(), session.getTitle(), session.getUpdatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse getHistory(String sessionId) {
        Long userId = authenticatedUserId();
        AiChatSession session = sessionRepository.findByIdAndUserId(sessionId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat session not found."));
        List<ChatMessageDto> messages = messageRepository
                .findAllBySessionIdOrderByCreatedAtAscIdAsc(sessionId)
                .stream()
                .map(message -> new ChatMessageDto(
                        message.getId(),
                        message.getRole().name(),
                        message.getContent(),
                        parseCitations(message.getCitationsJson()),
                        message.getTokensUsed(),
                        message.getCreatedAt()))
                .toList();
        List<PendingTaskActionDto> pendingActions = pendingActionRepository
                .findAllBySessionIdAndUserIdAndResolutionStatusAndExpiresAtAfterOrderByCreatedAtAsc(
                        sessionId, userId, ResolutionStatus.PENDING, Instant.now())
                .stream()
                .map(AiAssistantService::toPendingTaskAction)
                .toList();
        return new ChatHistoryResponse(session.getId(), session.getTitle(), messages, pendingActions);
    }

    @Transactional
    public ChatActionResolutionResponse confirmTaskAction(String actionId) {
        return resolvePendingAction(actionId, true);
    }

    @Transactional
    public ChatActionResolutionResponse cancelTaskAction(String actionId) {
        return resolvePendingAction(actionId, false);
    }

    private ChatActionResolutionResponse resolvePendingAction(String actionId, boolean confirm) {
        Long userId = authenticatedUserId();
        AiPendingAction action = pendingActionRepository.findByIdAndUserIdForUpdate(actionId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pending task action not found."));
        if (action.getResolutionStatus() != ResolutionStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pending task action has already been resolved.");
        }
        if (!action.getExpiresAt().isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Pending task action has expired.");
        }
        AiChatSession session = sessionRepository.findByIdAndUserId(action.getSessionId(), userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat session not found."));

        String answer;
        boolean tasksChanged;
        boolean projectsChanged;
        if (confirm) {
            switch (action.getOperation()) {
                case CREATE -> {
                    TaskResponse result = taskService.createTaskFromAssistant(action.toTaskAction());
                    answer = "Created task “" + result.title() + "”.";
                }
                case UPDATE -> {
                    TaskResponse result = taskService.updateTaskFromAssistant(action.toTaskAction());
                    answer = "Updated task “" + result.title() + "”.";
                }
                case DELETE -> {
                    TaskResponse result = taskService.deleteTaskFromAssistant(action.toTaskAction().taskId());
                    answer = "Deleted task “" + result.title() + "”.";
                }
                case CREATE_PROJECT -> {
                    ProjectResponse project = projectService.createProject(new ProjectWriteRequest(
                            action.getTitle(), action.getDescription()));
                    if (action.getTaskId() == null) {
                        answer = "Created project “" + project.name() + "”.";
                    } else {
                        TaskResponse task = taskService.assignTaskToProject(action.getTaskId(), project.id());
                        answer = "Created project “" + project.name() + "” and assigned task “"
                                + task.title() + "” to it.";
                    }
                }
                case ASSIGN_PROJECT -> {
                    TaskResponse task = taskService.assignTaskToProject(action.getTaskId(), action.getProjectId());
                    answer = "Assigned task “" + task.title() + "” to project “" + action.getTitle() + "”.";
                }
                case DELETE_PROJECT -> {
                    int deletedTasks = projectService.deleteProjectAndTasks(action.getProjectId());
                    answer = "Deleted project “" + action.getTitle()
                            + "” and deleted " + deletedTasks + " "
                            + (deletedTasks == 1 ? "assigned task" : "assigned tasks") + ".";
                }
                case NONE -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Pending task action is invalid.");
                default -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Pending task action is invalid.");
            }
            action.confirm();
            tasksChanged = switch (action.getOperation()) {
                case CREATE, UPDATE, DELETE -> true;
                case CREATE_PROJECT -> action.getTaskId() != null;
                case ASSIGN_PROJECT -> true;
                case DELETE_PROJECT -> true;
                case NONE -> false;
            };
            projectsChanged = action.getOperation() == TaskActionOperation.CREATE_PROJECT
                    || action.getOperation() == TaskActionOperation.DELETE_PROJECT;
        } else {
            action.cancel();
            answer = "Cancelled the proposed task change.";
            tasksChanged = false;
            projectsChanged = false;
        }

        pendingActionRepository.save(action);
        session.touch();
        sessionRepository.save(session);
        messageRepository.save(new AiChatMessage(
                session.getId(),
                AiChatMessage.Role.ASSISTANT,
                answer,
                serializeCitations(List.of()),
                0));
        return new ChatActionResolutionResponse(answer, tasksChanged, projectsChanged);
    }

    private Long authenticatedUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is unavailable.");
        }
        return userId;
    }

    private String createTitle(String query) {
        String normalized = query.strip().replaceAll("\\s+", " ");
        return normalized.length() > 255 ? normalized.substring(0, 252) + "..." : normalized;
    }

    private static TaskContextDto toTaskContext(
            TaskItem task,
            Map<String, String> projectRefsById,
            Map<String, String> projectNamesById) {
        String description = task.getDescription();
        if (description != null && description.length() > 1000) {
            description = description.substring(0, 1000);
        }
        return new TaskContextDto(
                task.getId(),
                task.getTitle(),
                description,
                task.getStatus().name(),
                task.getPriority().name(),
                task.getDueDate() == null ? null : task.getDueDate().toString(),
                projectRefsById.get(task.getProjectId()),
                projectNamesById.get(task.getProjectId()));
    }

    private ActionResult proposeExplicitProjectAction(
            String query,
            List<TaskItem> availableTasks,
            List<ProjectResponse> availableProjects,
            List<CitationDto> citations,
            String sessionId,
            Long userId) {
        if (isExplicitTaskAction(query, TaskActionOperation.DELETE_PROJECT)) {
            String projectName = extractProjectName(query);
            List<ProjectResponse> matchingProjects = availableProjects.stream()
                    .filter(project -> projectName != null
                            ? project.name().equalsIgnoreCase(projectName)
                            : query.toLowerCase(Locale.ROOT)
                                    .contains(project.name().toLowerCase(Locale.ROOT)))
                    .toList();
            if (matchingProjects.size() != 1) {
                return new ActionResult(
                        "I couldn't identify one saved project to delete. Try again with the project's exact name.",
                        citations,
                        null);
            }
            ProjectResponse project = matchingProjects.get(0);
            TaskActionDto action = new TaskActionDto(
                    TaskActionOperation.DELETE_PROJECT,
                    null,
                    project.name(),
                    null,
                    null,
                    null,
                    null,
                    false,
                    false,
                    project.id());
            return proposeTaskAction(
                    action, query, availableTasks, availableProjects, citations, sessionId, userId);
        }

        if (isExplicitTaskAction(query, TaskActionOperation.CREATE_PROJECT)) {
            String projectName = extractProjectName(query);
            if (projectName == null) {
                return new ActionResult(
                        "Tell me the new project's name, for example: “Create a project called Project 2.”",
                        citations,
                        null);
            }
            boolean alreadyExists = availableProjects.stream()
                    .anyMatch(project -> project.name().equalsIgnoreCase(projectName));
            if (alreadyExists) {
                return new ActionResult(
                        "A project named “" + projectName
                                + "” already exists. Ask me to assign the task to that project instead.",
                        citations,
                        null);
            }

            TaskItem targetTask = null;
            if (isExplicitProjectAssignment(query)) {
                targetTask = findTaskMentionedInQuery(query, availableTasks);
                if (targetTask == null) {
                    return new ActionResult(
                            "I couldn't identify one saved task to add to that project. Try again with the task's exact title.",
                            citations,
                            null);
                }
            }
            TaskActionDto action = new TaskActionDto(
                    TaskActionOperation.CREATE_PROJECT,
                    targetTask == null ? null : targetTask.getId(),
                    projectName,
                    null,
                    null,
                    null,
                    null,
                    false,
                    false);
            return proposeTaskAction(
                    action, query, availableTasks, availableProjects, citations, sessionId, userId);
        }

        if (isExplicitTaskAction(query, TaskActionOperation.ASSIGN_PROJECT)) {
            TaskItem targetTask = findTaskMentionedInQuery(query, availableTasks);
            if (targetTask == null) {
                return new ActionResult(
                        "I couldn't identify one saved task to assign. Try again with the task's exact title.",
                        citations,
                        null);
            }
            List<ProjectResponse> matchingProjects = availableProjects.stream()
                    .filter(project -> query.toLowerCase(Locale.ROOT)
                            .contains(project.name().toLowerCase(Locale.ROOT)))
                    .toList();
            if (matchingProjects.size() != 1) {
                return new ActionResult(
                        "I couldn't identify one saved project. Try again with the project's exact name.",
                        citations,
                        null);
            }
            ProjectResponse project = matchingProjects.get(0);
            TaskActionDto action = new TaskActionDto(
                    TaskActionOperation.ASSIGN_PROJECT,
                    targetTask.getId(),
                    project.name(),
                    null,
                    null,
                    null,
                    null,
                    false,
                    false,
                    project.id());
            return proposeTaskAction(
                    action, query, availableTasks, availableProjects, citations, sessionId, userId);
        }
        return null;
    }

    private static String extractProjectName(String query) {
        Matcher matcher = PROJECT_NAME.matcher(query);
        if (!matcher.find()) {
            return null;
        }
        String name = matcher.group(1).strip();
        if (name.length() >= 2) {
            char first = name.charAt(0);
            char last = name.charAt(name.length() - 1);
            if ((first == '"' && last == '"')
                    || (first == '\'' && last == '\'')
                    || (first == '“' && last == '”')) {
                name = name.substring(1, name.length() - 1).strip();
            }
        }
        return name.isBlank() || name.length() > 120 ? null : name;
    }

    private static TaskItem findTaskMentionedInQuery(String query, List<TaskItem> availableTasks) {
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        List<TaskItem> matches = availableTasks.stream()
                .filter(task -> normalizedQuery.contains(task.getTitle().toLowerCase(Locale.ROOT)))
                .toList();
        return matches.size() == 1 ? matches.get(0) : null;
    }

    private ActionResult proposeTaskAction(
            TaskActionDto action,
            String query,
            List<TaskItem> availableTasks,
            List<ProjectResponse> availableProjects,
            List<CitationDto> citations,
            String sessionId,
            Long userId) {
        if (action == null
                || action.operation() == null
                || action.operation() == TaskActionOperation.NONE
                || !isExplicitTaskAction(query, action.operation())) {
            return null;
        }

        TaskItem targetTask = null;
        switch (action.operation()) {
            case CREATE -> {
                if (action.title() == null || action.title().isBlank()) {
                    return new ActionResult("Please include a title so I can create the task.", List.of(), null);
                }
            }
            case CREATE_PROJECT -> {
                boolean assignmentRequested = isExplicitProjectAssignment(query);
                if (assignmentRequested) {
                    targetTask = findAvailableTask(action.taskId(), query, availableTasks);
                    if (targetTask == null) {
                        return new ActionResult(
                                "I couldn't identify the task to add to that project. Check My tasks and try again with its title.",
                                List.of(),
                                null);
                    }
                }
                action = new TaskActionDto(
                        TaskActionOperation.CREATE_PROJECT,
                        targetTask == null ? null : targetTask.getId(),
                        action.title(),
                        action.description(),
                        null,
                        null,
                        null,
                        false,
                        false);
            }
            case ASSIGN_PROJECT -> {
                targetTask = findAvailableTask(action.taskId(), query, availableTasks);
                if (targetTask == null) {
                    return new ActionResult(
                            "I couldn't identify that task in your saved task list. Check My tasks and try again with its title.",
                            List.of(),
                            null);
                }
                String requestedProjectId = action.projectId();
                ProjectResponse targetProject = availableProjects.stream()
                        .filter(project -> project.id().equals(requestedProjectId))
                        .findFirst()
                        .orElse(null);
                if (targetProject == null) {
                    return new ActionResult(
                            "I couldn't identify that project in your saved projects. Check your projects and try again with its name.",
                            List.of(),
                            null);
                }
                action = new TaskActionDto(
                        TaskActionOperation.ASSIGN_PROJECT,
                        targetTask.getId(),
                        targetProject.name(),
                        null,
                        null,
                        null,
                        null,
                        false,
                        false,
                        targetProject.id());
            }
            case DELETE_PROJECT -> {
                if (action.projectId() == null
                        || action.projectId().isBlank()
                        || action.title() == null
                        || action.title().isBlank()) {
                    return new ActionResult(
                            "I couldn't identify that project. Try again with the project’s exact name.",
                            List.of(),
                            null);
                }
            }
            case UPDATE, DELETE -> {
                targetTask = findAvailableTask(action.taskId(), query, availableTasks);
                if (targetTask == null) {
                    return new ActionResult(
                            "I couldn't identify that task in your saved task list. Check My tasks and try again with its title.",
                            List.of(),
                            null);
                }
                if (action.operation() == TaskActionOperation.UPDATE
                        && action.title() == null
                        && action.description() == null
                        && action.status() == null
                        && action.priority() == null
                        && action.dueDate() == null
                        && !action.clearDescription()
                        && !action.clearDueDate()) {
                    return new ActionResult(
                            "Tell me what you would like to change about that task.",
                            List.of(),
                            null);
                }
            }
            case NONE -> {
                return null;
            }
        }

        AiPendingAction pendingAction = pendingActionRepository.save(new AiPendingAction(
                UUID.randomUUID().toString(),
                userId,
                sessionId,
                action,
                targetTask == null ? null : targetTask.getTitle(),
                Instant.now().plus(PENDING_ACTION_LIFETIME)));
        String subject = targetTask == null ? action.title() : targetTask.getTitle();
        String answer = switch (action.operation()) {
            case CREATE -> "Proposed creating task “" + subject
                    + "”. Confirm the card below within 15 minutes to save it.";
            case UPDATE -> "Proposed changes to task “" + subject
                    + "”. Review and confirm the card below within 15 minutes to save them.";
            case DELETE -> "Proposed deleting task “" + subject
                    + "”. This cannot be undone; confirm the card below within 15 minutes to delete it.";
            case CREATE_PROJECT -> targetTask == null
                    ? "Proposed creating project “" + action.title()
                            + "”. Confirm the card below within 15 minutes to save it."
                    : "Proposed creating project “" + action.title() + "” and assigning task “"
                            + targetTask.getTitle()
                            + "” to it. Confirm the card below within 15 minutes to save the changes.";
            case ASSIGN_PROJECT -> "Proposed assigning task “" + targetTask.getTitle()
                    + "” to project “" + action.title()
                    + "”. Confirm the card below within 15 minutes to save the change.";
            case DELETE_PROJECT -> "Proposed deleting project “" + action.title()
                    + "” and all tasks assigned to it. This cannot be undone. Confirm the card below within 15 minutes.";
            case NONE -> throw new IllegalStateException("A pending task action cannot have operation NONE.");
        };
        return new ActionResult(answer, citations, toPendingTaskAction(pendingAction));
    }

    private TaskItem findAvailableTask(String taskId, String query, List<TaskItem> availableTasks) {
        if (taskId == null) {
            return null;
        }
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        List<TaskItem> titleMatches = availableTasks.stream()
                .filter(task -> normalizedQuery.contains(task.getTitle().toLowerCase(Locale.ROOT)))
                .toList();
        if (titleMatches.size() == 1) {
            return titleMatches.get(0).getId().equals(taskId) ? titleMatches.get(0) : null;
        }
        return titleMatches.isEmpty()
                && availableTasks.size() == 1
                && availableTasks.get(0).getId().equals(taskId)
                ? availableTasks.get(0)
                : null;
    }

    static boolean isExplicitTaskAction(String query, TaskActionOperation operation) {
        Matcher command = TASK_COMMAND_START.matcher(query);
        if (!command.find()) {
            return false;
        }

        String verb = command.group(1).toLowerCase(Locale.ROOT);
        boolean referencesTask = TASK_REFERENCE.matcher(query).find()
                || (operation != TaskActionOperation.CREATE && TASK_PRONOUN.matcher(query).find());
        return switch (operation) {
            case CREATE -> referencesTask && List.of("create", "add", "make", "schedule").contains(verb);
            case UPDATE -> referencesTask && List.of(
                    "update", "edit", "change", "rename", "set", "move", "reschedule",
                    "mark", "complete", "finish").contains(verb);
            case DELETE -> referencesTask && List.of("delete", "remove").contains(verb);
            case CREATE_PROJECT -> PROJECT_REFERENCE.matcher(query).find()
                    && List.of("create", "add", "make").contains(verb);
            case ASSIGN_PROJECT -> isExplicitProjectAssignment(query)
                    && List.of("assign", "map", "move", "add", "put", "link", "set").contains(verb);
            case DELETE_PROJECT -> PROJECT_REFERENCE.matcher(query).find()
                    && PROJECT_DELETION_COMMAND.matcher(query).find();
            case NONE -> false;
        };
    }

    private static boolean isExplicitProjectAssignment(String query) {
        return PROJECT_ASSIGNMENT_COMMAND.matcher(query).find()
                && TASK_REFERENCE.matcher(query).find()
                && PROJECT_REFERENCE.matcher(query).find();
    }

    private static PendingTaskActionDto toPendingTaskAction(AiPendingAction action) {
        return new PendingTaskActionDto(
                action.getId(),
                action.getOperation(),
                action.getTaskTitle(),
                action.getTitle(),
                action.getDescription(),
                action.getTaskStatus(),
                action.getTaskPriority(),
                action.getDueDate(),
                action.isClearDescription(),
                action.isClearDueDate(),
                action.getProjectId(),
                action.getExpiresAt());
    }

    private record ActionResult(
            String answer,
            List<CitationDto> citations,
            PendingTaskActionDto pendingAction) {
    }

    private String serializeCitations(List<CitationDto> citations) {
        try {
            return objectMapper.writeValueAsString(citations);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize GenAI citations.", exception);
        }
    }

    private List<CitationDto> parseCitations(String citationsJson) {
        if (citationsJson == null || citationsJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(citationsJson, new TypeReference<>() {
            });
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not deserialize saved chat citations.", exception);
        }
    }
}
