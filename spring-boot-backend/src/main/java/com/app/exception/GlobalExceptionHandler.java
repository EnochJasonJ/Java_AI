package com.app.exception;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private final ObjectMapper objectMapper;

    public GlobalExceptionHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorPayload> handleResponseStatus(
            ResponseStatusException exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        return error(status, exception.getReason(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorPayload> handleValidation(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "Request validation failed.", request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorPayload> handleMalformedJson(HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "Request body is missing or malformed.", request);
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<ErrorPayload> handleGenAiHttpError(
            RestClientResponseException exception, HttpServletRequest request) {
        String scopeRejectionMessage = scopeRejectionMessage(exception);
        if (scopeRejectionMessage != null) {
            return error(HttpStatus.UNPROCESSABLE_ENTITY, scopeRejectionMessage, request);
        }
        String message = exception.getStatusCode().value() == 422
                ? validationErrorMessage(exception)
                : "GenAI service returned HTTP " + exception.getStatusCode().value() + ".";
        return error(
                HttpStatus.BAD_GATEWAY,
                message,
                request);
    }

    private String scopeRejectionMessage(RestClientResponseException exception) {
        if (exception.getStatusCode().value() != 422) {
            return null;
        }
        try {
            JsonNode detail = objectMapper.readTree(exception.getResponseBodyAsString()).path("detail");
            if (!"QUERY_OUT_OF_SCOPE".equals(detail.path("code").asText())) {
                return null;
            }
            String message = detail.path("message").asText();
            return message.isBlank()
                    ? "I can only help with tasks and project planning."
                    : message;
        } catch (JsonProcessingException ignored) {
            return null;
        }
    }

    private String validationErrorMessage(RestClientResponseException exception) {
        try {
            JsonNode detail = objectMapper.readTree(exception.getResponseBodyAsString()).path("detail");
            if (detail.isArray()) {
                List<String> failures = StreamSupport.stream(detail.spliterator(), false)
                        .limit(3)
                        .map(this::formatValidationError)
                        .filter(message -> !message.isBlank())
                        .toList();
                if (!failures.isEmpty()) {
                    return "GenAI request validation failed: " + String.join("; ", failures) + ".";
                }
            }
        } catch (JsonProcessingException ignored) {
            return "GenAI service returned HTTP 422.";
        }
        return "GenAI service returned HTTP 422.";
    }

    private String formatValidationError(JsonNode detail) {
        String location = StreamSupport.stream(detail.path("loc").spliterator(), false)
                .map(JsonNode::asText)
                .filter(part -> !part.equals("body"))
                .collect(Collectors.joining("."));
        String message = detail.path("msg").asText();
        return location.isBlank() || message.isBlank() ? "" : location + ": " + message;
    }

    @ExceptionHandler(ResourceAccessException.class)
    public ResponseEntity<ErrorPayload> handleGenAiConnectionError(
            ResourceAccessException exception, HttpServletRequest request) {
        if (hasTimeoutCause(exception)) {
            return error(HttpStatus.GATEWAY_TIMEOUT, "GenAI service request timed out.", request);
        }
        return error(HttpStatus.SERVICE_UNAVAILABLE, "GenAI service is unavailable.", request);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ErrorPayload> handleDatabaseError(HttpServletRequest request) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "Database operation failed.", request);
    }

    private boolean hasTimeoutCause(Throwable throwable) {
        Throwable cause = throwable;
        while (cause != null) {
            if (cause instanceof SocketTimeoutException) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }

    private ResponseEntity<ErrorPayload> error(HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(new ErrorPayload(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message == null ? status.getReasonPhrase() : message,
                request.getRequestURI()));
    }

    public record ErrorPayload(Instant timestamp, int status, String error, String message, String path) {
    }
}
