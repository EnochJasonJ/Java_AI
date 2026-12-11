package com.app.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.RestClientResponseException;

class GlobalExceptionHandlerTest {
    @Test
    void preservesOutOfScopeStatusAndUserMessage() {
        String responseBody = """
                {"detail":{"code":"QUERY_OUT_OF_SCOPE","message":"I can only help with tasks and project planning."}}
                """;
        RestClientResponseException exception = new RestClientResponseException(
                "Unprocessable Entity",
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Unprocessable Entity",
                HttpHeaders.EMPTY,
                responseBody.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/ai/chat");

        var response = new GlobalExceptionHandler(new ObjectMapper())
                .handleGenAiHttpError(exception, request);

        assertEquals(422, response.getStatusCode().value());
        assertEquals(
                "I can only help with tasks and project planning.",
                response.getBody().message());
    }

    @Test
    void reportsValidationLocationWithoutEchoingSubmittedTaskData() {
        String responseBody = """
                {"detail":[{"loc":["body","tasks",0,"dueDate"],"msg":"Input should be a valid string","input":"private task"}]}
                """;
        RestClientResponseException exception = new RestClientResponseException(
                "Unprocessable Entity",
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Unprocessable Entity",
                HttpHeaders.EMPTY,
                responseBody.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/ai/chat");

        GlobalExceptionHandler.ErrorPayload payload = new GlobalExceptionHandler(new ObjectMapper())
                .handleGenAiHttpError(exception, request)
                .getBody();

        assertEquals(502, payload.status());
        assertTrue(payload.message().contains("tasks.0.dueDate"));
        assertTrue(payload.message().contains("Input should be a valid string"));
        assertFalse(payload.message().contains("private task"));
    }
}
