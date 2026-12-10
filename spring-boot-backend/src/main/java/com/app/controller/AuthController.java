package com.app.controller;

import com.app.dto.GenAiDtos.AuthResponse;
import com.app.dto.GenAiDtos.LoginRequest;
import com.app.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final JwtService jwtService;
    private final boolean mockLoginEnabled;

    public AuthController(
            JwtService jwtService,
            @Value("${app.auth.mock-login-enabled:false}") boolean mockLoginEnabled) {
        this.jwtService = jwtService;
        this.mockLoginEnabled = mockLoginEnabled;
    }

    @PostMapping("/token")
    public AuthResponse issueTestToken(@Valid @RequestBody LoginRequest request) {
        if (!mockLoginEnabled) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Endpoint not found.");
        }
        return jwtService.createAuthResponse(request.userId());
    }
}
