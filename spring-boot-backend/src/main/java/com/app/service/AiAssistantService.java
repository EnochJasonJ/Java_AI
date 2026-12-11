package com.app.service;

import com.app.dto.GenAiDtos.ChatActionResolutionResponse;
import com.app.dto.GenAiDtos.ChatHistoryResponse;
import com.app.dto.GenAiDtos.ChatMessageDto;
import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.ChatQueryResponse;
import com.app.dto.GenAiDtos.ChatSessionSummary;
import com.app.dto.GenAiDtos.CitationDto;
import com.app.dto.GenAiDtos.PendingTaskActionDto;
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
    private static final int MAX_RESPONSE_CHARACTERS = 6000;
    private static final int MAX_CITATIONS = 30;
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
    private static final Duration PENDING_ACTION_LIFETIME = Duration.ofMinutes(15);

    private final AiChatSessionRepository sessionRepository;
    private final AiChatMessageRepository messageRepository;
    private final AiPendingActionRepository pendingActionRepository;
    private final TaskRepository taskRepository;
    private final TaskService taskService;
    private final AiRateLimiter aiRateLimiter;
    private final RestClient genAiRestClient;
    private final ObjectMapper objectMapper;

    public AiAssistantService(
            AiChatSessionRepository sessionRepository,
            AiChatMessageRepository messageRepository,
            AiPendingActionRepository pendingActionRepository,
            TaskRepository taskRepository,
            TaskService taskService,
            AiRateLimiter aiRateLimiter,
            RestClient genAiRestClient,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.pendingActionRepository = pendingActionRepository;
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
        List<TaskContextDto> tasks = availableTasks.stream()
                .map(AiAssistantService::toTaskContext)
                .toList();
        PythonRagResponse response = genAiRestClient.post()
                .uri("/ai/rag")
                .body(new PythonRagRequest(
                        session.getId(), request.query(), userId, tasks, tasksTruncated))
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
        ActionResult actionResult = proposeTaskAction(
                response.taskAction(),
                request.query(),
                availableTasks,
                citations,
                session.getId(),
                userId);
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
        if (action != null
                && ((action.taskId() != null && action.taskId().length() > 36)
                        || (action.title() != null && action.title().length() > 255)
                        || (action.description() != null && action.description().length() > 5000))) {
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
        if (confirm) {
            TaskResponse result = switch (action.getOperation()) {
                case CREATE -> taskService.createTaskFromAssistant(action.toTaskAction());
                case UPDATE -> taskService.updateTaskFromAssistant(action.toTaskAction());
                case DELETE -> taskService.deleteTaskFromAssistant(action.toTaskAction().taskId());
                case NONE -> throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Pending task action is invalid.");
            };
            action.confirm();
            answer = switch (action.getOperation()) {
                case CREATE -> "Created task “" + result.title() + "”.";
                case UPDATE -> "Updated task “" + result.title() + "”.";
                case DELETE -> "Deleted task “" + result.title() + "”.";
                case NONE -> throw new IllegalStateException("A pending task action cannot have operation NONE.");
            };
            tasksChanged = true;
        } else {
            action.cancel();
            answer = "Cancelled the proposed task change.";
            tasksChanged = false;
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
        return new ChatActionResolutionResponse(answer, tasksChanged);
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

    private ActionResult proposeTaskAction(
            TaskActionDto action,
            String query,
            List<TaskItem> availableTasks,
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
