package com.app.controller;

import com.app.dto.GenAiDtos.ChatQueryRequest;
import com.app.dto.GenAiDtos.ChatQueryResponse;
import com.app.service.AiAssistantService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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
}
