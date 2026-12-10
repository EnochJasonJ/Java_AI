package com.app.service;

import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.ChatQueryResponse;
import com.app.dto.GenAiDtos.CitationDto;
import com.app.dto.GenAiDtos.PythonRagRequest;
import com.app.dto.GenAiDtos.PythonRagResponse;
import com.app.entity.AiChatMessage;
import com.app.entity.AiChatSession;
import com.app.repository.AiChatMessageRepository;
import com.app.repository.AiChatSessionRepository;
import com.app.security.AiRateLimiter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AiAssistantService {
    private final AiChatSessionRepository sessionRepository;
    private final AiChatMessageRepository messageRepository;
    private final AiRateLimiter aiRateLimiter;
    private final RestClient genAiRestClient;
    private final ObjectMapper objectMapper;

    public AiAssistantService(
            AiChatSessionRepository sessionRepository,
            AiChatMessageRepository messageRepository,
            AiRateLimiter aiRateLimiter,
            RestClient genAiRestClient,
            ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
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

        PythonRagResponse response = genAiRestClient.post()
                .uri("/ai/rag")
                .body(new PythonRagRequest(session.getId(), request.query(), userId))
                .retrieve()
                .body(PythonRagResponse.class);
        if (response == null || response.answer() == null || response.answer().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GenAI service returned an empty response.");
        }

        List<CitationDto> citations = response.citations() == null ? List.of() : response.citations();
        int tokensUsed = response.tokensUsed() == null ? 0 : response.tokensUsed();
        messageRepository.save(new AiChatMessage(
                session.getId(),
                AiChatMessage.Role.ASSISTANT,
                response.answer(),
                serializeCitations(citations),
                tokensUsed));

        return new ChatQueryResponse(session.getId(), response.answer(), citations, tokensUsed);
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

    private String serializeCitations(List<CitationDto> citations) {
        try {
            return objectMapper.writeValueAsString(citations);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize GenAI citations.", exception);
        }
    }
}
