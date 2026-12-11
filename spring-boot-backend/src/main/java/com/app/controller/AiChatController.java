package com.app.controller;

import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.ChatQueryResponse;
import com.app.dto.GenAiDtos.ChatHistoryResponse;
import com.app.dto.GenAiDtos.ChatActionResolutionResponse;
import com.app.dto.GenAiDtos.ChatSessionSummary;
import com.app.service.AiAssistantService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiChatController {
    private final AiAssistantService aiAssistantService;

    public AiChatController(AiAssistantService aiAssistantService) {
        this.aiAssistantService = aiAssistantService;
    }

    @PostMapping("/chat")
    @SecurityRequirement(name = "bearerAuth")
    public ChatQueryResponse chat(@Valid @RequestBody ChatQueryRequest request) {
        return aiAssistantService.chat(request);
    }

    @GetMapping("/sessions")
    @SecurityRequirement(name = "bearerAuth")
    public List<ChatSessionSummary> listSessions() {
        return aiAssistantService.listSessions();
    }

    @GetMapping("/sessions/{sessionId}")
    @SecurityRequirement(name = "bearerAuth")
    public ChatHistoryResponse getHistory(@PathVariable String sessionId) {
        return aiAssistantService.getHistory(sessionId);
    }

    @PostMapping("/actions/{actionId}/confirm")
    @SecurityRequirement(name = "bearerAuth")
    public ChatActionResolutionResponse confirmTaskAction(@PathVariable String actionId) {
        return aiAssistantService.confirmTaskAction(actionId);
    }

    @PostMapping("/actions/{actionId}/cancel")
    @SecurityRequirement(name = "bearerAuth")
    public ChatActionResolutionResponse cancelTaskAction(@PathVariable String actionId) {
        return aiAssistantService.cancelTaskAction(actionId);
    }
}
