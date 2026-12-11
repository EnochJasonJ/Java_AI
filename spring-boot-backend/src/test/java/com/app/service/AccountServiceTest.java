package com.app.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.app.dto.GenAiDtos.AuthResponse;
import com.app.dto.GenAiDtos.LoginRequest;
import com.app.dto.GenAiDtos.RegisterRequest;
import com.app.entity.UserAccount;
import com.app.repository.UserAccountRepository;
import com.app.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AccountService accountService;

    private BCryptPasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        accountService = new AccountService(userAccountRepository, passwordEncoder, jwtService);
    }

    @Test
    void registrationNormalizesEmailAndStoresOnlyPasswordHash() {
        when(userAccountRepository.existsByEmail("person@example.com")).thenReturn(false);
        when(userAccountRepository.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", 7L);
            return account;
        });
        AuthResponse expected = new AuthResponse("signed-token", "Bearer", 3600, 7L, "person@example.com");
        when(jwtService.createAuthResponse(7L, "person@example.com")).thenReturn(expected);

        AuthResponse response = accountService.register(
                new RegisterRequest(" Person@Example.com ", "a-long-test-password"));

        ArgumentCaptor<UserAccount> accountCaptor = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).saveAndFlush(accountCaptor.capture());
        UserAccount saved = accountCaptor.getValue();
        assertEquals("person@example.com", saved.getEmail());
        assertNotEquals("a-long-test-password", saved.getPasswordHash());
        org.junit.jupiter.api.Assertions.assertTrue(
                passwordEncoder.matches("a-long-test-password", saved.getPasswordHash()));
        assertEquals(expected, response);
    }

    @Test
    void duplicateEmailReturnsConflict() {
        when(userAccountRepository.existsByEmail("person@example.com")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> accountService.register(
                        new RegisterRequest("person@example.com", "a-long-test-password")));

        assertEquals(409, exception.getStatusCode().value());
        verify(userAccountRepository, never()).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void loginUsesNormalizedEmailAndRejectsIncorrectPassword() {
        UserAccount account = new UserAccount(
                "person@example.com", passwordEncoder.encode("a-long-test-password"));
        when(userAccountRepository.findByEmail("person@example.com")).thenReturn(java.util.Optional.of(account));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> accountService.login(new LoginRequest(" PERSON@example.com ", "wrong-password")));

        assertEquals(401, exception.getStatusCode().value());
        verify(jwtService, never()).createAuthResponse(any(), any());
    }
}
