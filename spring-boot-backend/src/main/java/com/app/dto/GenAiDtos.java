package com.app.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public final class GenAiDtos {
    private GenAiDtos() {
    }

    public record PythonRagRequest(String sessionId, String query, Long userId) {
    }

    public record CitationDto(String source, String snippet) {
    }

    public record PythonRagResponse(String answer, List<CitationDto> citations, Integer tokensUsed) {
    }

    public record ChatQueryRequest(String sessionId, @NotBlank String query) {
    }

    public record ChatQueryResponse(
            String sessionId,
            String answer,
            List<CitationDto> citations,
            Integer tokensUsed) {
    }

    public record LoginRequest(@Min(1) long userId) {
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresIn) {
    }
}
