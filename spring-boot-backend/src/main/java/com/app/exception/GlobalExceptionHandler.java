package com.app.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.Map;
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
        return error(
                HttpStatus.BAD_GATEWAY,
                "GenAI service returned HTTP " + exception.getStatusCode().value() + ".",
                request);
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
