package com.app.service;

import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.ChatQueryResponse;
import com.app.dto.GenAiDtos.ChatHistoryResponse;
import com.app.dto.GenAiDtos.ChatMessageDto;
import com.app.dto.GenAiDtos.ChatSessionSummary;
import com.app.dto.GenAiDtos.CitationDto;
import com.app.dto.GenAiDtos.TaskActionDto;
import com.app.dto.GenAiDtos.TaskActionOperation;
import com.app.dto.GenAiDtos.PythonRagRequest;
import com.app.dto.GenAiDtos.PythonRagResponse;
import com.app.dto.GenAiDtos.TaskContextDto;
import com.app.dto.GenAiDtos.TaskResponse;
import com.app.entity.AiChatMessage;
import com.app.entity.AiChatSession;
import com.app.entity.TaskItem;
import com.app.repository.AiChatMessageRepository;
import com.app.repository.AiChatSessionRepository;
import com.app.repository.TaskRepository;
import com.app.security.AiRateLimiter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Locale;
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
    private static final Pattern TASK_COMMAND_START = Pattern.compile(
            "^\\s*(?:(?:please|can you|could you|would you|will you|i want to|i need you to)\\s+)*"
                    + "(create|add|make|schedule|update|edit|change|rename|set|move|reschedule|"
                    + "mark|complete|finish|delete|remove)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TASK_REFERENCE = Pattern.compile(
            "\\b(?:task|tasks|todo|to-do)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TASK_PRONOUN = Pattern.compile(
            "\\b(?:it|that one|this one)\\b",
            Pattern.CASE_INSENSITIVE);

    private final AiChatSessionRepository sessionRepository;
    private final AiChatMessageRepository messageRepository;
    private final TaskRepository taskRepository;
    private final TaskService taskService;
    private final AiRateLimiter aiRateLimiter;
    private final RestClient genAiRestClient;
    private final ObjectMapper objectMapper;

    public AiAssistantService(
            AiChatSessionRepository sessionRepository,
            AiChatMessageRepository messageRepository,
            TaskRepository taskRepository,
            TaskService taskService,
            AiRateLimiter aiRateLimiter,
            RestClient genAiRestClient,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.taskRepository = taskRepository;
        this.taskService = taskService;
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
            session = sessionRepository.save(new AiChatSession(id, userId, createTitle(request.query())));
        } else {
            session = sessionRepository.findByIdAndUserId(request.sessionId(), userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat session not found."));
            session.touch();
            sessionRepository.save(session);
        }

        messageRepository.save(new AiChatMessage(
                session.getId(), AiChatMessage.Role.USER, request.query(), null, 0));

        List<TaskItem> recentTasks = taskRepository
                .findTop31ByUserIdOrderByUpdatedAtDesc(userId);
        boolean tasksTruncated = recentTasks.size() > 30;
        List<TaskItem> availableTasks = recentTasks.stream()
                .limit(30)
                .toList();
        List<TaskContextDto> tasks = availableTasks.stream()
                .map(AiAssistantService::toTaskContext)
                .toList();
        PythonRagResponse response = genAiRestClient.post()
                .uri("/ai/rag")
                .body(new PythonRagRequest(
                        session.getId(), request.query(), userId, tasks, tasksTruncated))
                .retrieve()
                .body(PythonRagResponse.class);
        if (response == null || response.answer() == null || response.answer().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GenAI service returned an empty response.");
        }

        List<CitationDto> citations = response.citations() == null ? List.of() : response.citations();
        String answer = response.answer();
        ActionResult actionResult = applyTaskAction(response.taskAction(), request.query(), availableTasks);
        if (actionResult != null) {
            answer = actionResult.answer();
            citations = actionResult.citations();
        }
        int tokensUsed = response.tokensUsed() == null ? 0 : response.tokensUsed();
        boolean tasksChanged = actionResult != null && actionResult.tasksChanged();
        messageRepository.save(new AiChatMessage(
                session.getId(),
                AiChatMessage.Role.ASSISTANT,
                answer,
                serializeCitations(citations),
                tokensUsed));

        return new ChatQueryResponse(session.getId(), answer, citations, tokensUsed, tasksChanged);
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
        return new ChatHistoryResponse(session.getId(), session.getTitle(), messages);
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

    private static TaskContextDto toTaskContext(TaskItem task) {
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
                task.getDueDate() == null ? null : task.getDueDate().toString());
    }

    private ActionResult applyTaskAction(
            TaskActionDto action,
            String query,
            List<TaskItem> availableTasks) {
        if (action == null
                || action.operation() == null
                || action.operation() == TaskActionOperation.NONE
                || !isExplicitTaskAction(query, action.operation())) {
            return null;
        }

        return switch (action.operation()) {
            case CREATE -> createTaskFromAssistant(action);
            case UPDATE -> updateTaskFromAssistant(action, query, availableTasks);
            case DELETE -> deleteTaskFromAssistant(action, query, availableTasks);
            case NONE -> null;
        };
    }

    private ActionResult createTaskFromAssistant(TaskActionDto action) {
        if (action.title() == null || action.title().isBlank()) {
            return new ActionResult("Please include a title so I can create the task.", List.of(), false);
        }
        TaskResponse created = taskService.createTaskFromAssistant(action);
        return new ActionResult(
                "Created task “" + created.title() + "”.",
                List.of(toCitation(created)),
                true);
    }

    private ActionResult updateTaskFromAssistant(
            TaskActionDto action,
            String query,
            List<TaskItem> availableTasks) {
        if (!isAvailableTask(action.taskId(), query, availableTasks)) {
            return new ActionResult(
                    "I couldn't identify that task in your saved task list. Check My tasks and try again with its title.",
                    List.of(),
                    false);
        }
        if (action.title() == null
                && action.description() == null
                && action.status() == null
                && action.priority() == null
                && action.dueDate() == null
                && !action.clearDescription()
                && !action.clearDueDate()) {
            return new ActionResult("Tell me what you would like to change about that task.", List.of(), false);
        }

        TaskResponse updated = taskService.updateTaskFromAssistant(action);
        return new ActionResult(
                "Updated task “" + updated.title() + "”.",
                List.of(toCitation(updated)),
                true);
    }

    private ActionResult deleteTaskFromAssistant(
            TaskActionDto action,
            String query,
            List<TaskItem> availableTasks) {
        if (!isAvailableTask(action.taskId(), query, availableTasks)) {
            return new ActionResult(
                    "I couldn't identify that task in your saved task list. Check My tasks and try again with its title.",
                    List.of(),
                    false);
        }

        TaskResponse deleted = taskService.deleteTaskFromAssistant(action.taskId());
        return new ActionResult("Deleted task “" + deleted.title() + "”.", List.of(), true);
    }

    private boolean isAvailableTask(String taskId, String query, List<TaskItem> availableTasks) {
        if (taskId == null) {
            return false;
        }
        String normalizedQuery = query.toLowerCase(Locale.ROOT);
        List<TaskItem> titleMatches = availableTasks.stream()
                .filter(task -> normalizedQuery.contains(task.getTitle().toLowerCase(Locale.ROOT)))
                .toList();
        if (titleMatches.size() == 1) {
            return titleMatches.get(0).getId().equals(taskId);
        }
        return titleMatches.isEmpty()
                && availableTasks.size() == 1
                && availableTasks.get(0).getId().equals(taskId);
    }

    static boolean isExplicitTaskAction(String query, TaskActionOperation operation) {
        Matcher command = TASK_COMMAND_START.matcher(query);
        boolean referencesTask = TASK_REFERENCE.matcher(query).find()
                || (operation != TaskActionOperation.CREATE && TASK_PRONOUN.matcher(query).find());
        if (!command.find() || !referencesTask) {
            return false;
        }

        String verb = command.group(1).toLowerCase(Locale.ROOT);
        return switch (operation) {
            case CREATE -> List.of("create", "add", "make", "schedule").contains(verb);
            case UPDATE -> List.of(
                    "update", "edit", "change", "rename", "set", "move", "reschedule",
                    "mark", "complete", "finish").contains(verb);
            case DELETE -> List.of("delete", "remove").contains(verb);
            case NONE -> false;
        };
    }

    private static CitationDto toCitation(TaskResponse task) {
        String snippet = task.title() + " — " + task.status() + ", " + task.priority() + " priority";
        if (task.dueDate() != null) {
            snippet += ", due " + task.dueDate();
        }
        if (task.description() != null && !task.description().isBlank()) {
            snippet += ". " + task.description().substring(0, Math.min(280, task.description().length()));
        }
        return new CitationDto("task/" + task.id(), snippet);
    }

    private record ActionResult(String answer, List<CitationDto> citations, boolean tasksChanged) {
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
