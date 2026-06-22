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
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        try {
            var command = new RegisterUserCommand(
                    request.email(),
                    request.password(),
                    request.firstName(),
                    request.lastName()
            );
            log.info("Register user command: {}", command);
            registerUserUseCase.register(command);

            // Generate token for immediate login after registration
            var authCommand = new AuthenticateUserCommand(request.email(), request.password());
            var authResult = authenticateUserUseCase.authenticate(authCommand);

            var response = AuthResponse.from(
                    authResult.token(),
                    authResult.expiresIn(),
                    authResult.userId(),
                    authResult.email()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(response);

        } catch (EmailAlreadyExistsException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("EMAIL_ALREADY_EXISTS", e.getMessage()));
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            var command = new AuthenticateUserCommand(request.email(), request.password());
            var authResult = authenticateUserUseCase.authenticate(command);

            var response = AuthResponse.from(
                    authResult.token(),
                    authResult.expiresIn(),
                    authResult.userId(),
                    authResult.email()
            );

            return ResponseEntity.ok(response);

        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("AUTHENTICATION_ERROR", "Invalid email or password"));
        }
    }

    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(
            @Valid @RequestBody ChangePasswordRequest request,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        try {
            var command = new ChangePasswordCommand(
                    principal.getUserId(),
                    request.currentPassword(),
                    request.newPassword()
            );
            changePasswordUseCase.changePassword(command);
            return ResponseEntity.ok().build();
        } catch (InvalidCurrentPasswordException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("INVALID_CURRENT_PASSWORD", e.getMessage()));
        }
    }
}