package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.ChangePasswordRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.LoginRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.RegisterRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.AuthResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.ErrorResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.auth.AuthenticateUserCommand;
import com.autolendio.autolendio_analytics.application.dto.auth.ChangePasswordCommand;
import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.application.service.AuthenticateUserService;
import com.autolendio.autolendio_analytics.application.service.ChangePasswordService;
import com.autolendio.autolendio_analytics.application.service.RegisterUserService;
import com.autolendio.autolendio_analytics.domain.exception.AuthenticationException;
import com.autolendio.autolendio_analytics.domain.exception.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.exception.InvalidCurrentPasswordException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final RegisterUserService registerUserUseCase;
    private final AuthenticateUserService authenticateUserUseCase;
    private final ChangePasswordService changePasswordUseCase;

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        String ip = resolveClientIp(httpRequest);
        log.info("Register attempt: email={}, ip={}", request.email(), ip);
        try {
            var command = new RegisterUserCommand(
                    request.email(),
                    request.password(),
                    request.firstName(),
                    request.lastName()
            );
            registerUserUseCase.register(command);

            // Generate token for immediate login after registration
            var authCommand = new AuthenticateUserCommand(request.email(), request.password());
            var authResult = authenticateUserUseCase.authenticate(authCommand);

            log.info("Registration successful: email={}, userId={}, ip={}", authResult.email(), authResult.userId(), ip);

            var response = AuthResponse.from(
                    authResult.token(),
                    authResult.expiresIn(),
                    authResult.userId(),
                    authResult.email()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (EmailAlreadyExistsException e) {
            log.warn("Registration failed - email already exists: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("EMAIL_ALREADY_EXISTS", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String ip = resolveClientIp(httpRequest);
        log.info("Login attempt: email={}, ip={}", request.email(), ip);
        try {
            var command = new AuthenticateUserCommand(request.email(), request.password());
            var authResult = authenticateUserUseCase.authenticate(command);

            log.info("Login successful: email={}, userId={}, ip={}", authResult.email(), authResult.userId(), ip);

            var response = AuthResponse.from(
                    authResult.token(),
                    authResult.expiresIn(),
                    authResult.userId(),
                    authResult.email()
            );

            return ResponseEntity.ok(response);

        } catch (AuthenticationException e) {
            log.warn("Login failed - invalid credentials: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("AUTHENTICATION_ERROR", "Invalid email or password"));
        }
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal CustomUserDetails principal,
            HttpServletRequest httpRequest
    ) {
        String ip = resolveClientIp(httpRequest);
        log.info("Change-password attempt: email={}, ip={}", principal.getEmail(), ip);
        try {
            var command = new ChangePasswordCommand(
                    principal.getUserId(),
                    request.currentPassword(),
                    request.newPassword()
            );
            changePasswordUseCase.changePassword(command);
            log.info("Change-password successful: email={}, ip={}", principal.getEmail(), ip);
            return ResponseEntity.ok().build();
        } catch (InvalidCurrentPasswordException e) {
            log.warn("Change-password failed - wrong current password: email={}, ip={}", principal.getEmail(), ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("INVALID_CURRENT_PASSWORD", e.getMessage()));
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}