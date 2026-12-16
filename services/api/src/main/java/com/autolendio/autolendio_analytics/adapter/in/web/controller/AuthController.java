package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.ChangePasswordRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.ForgotPasswordRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.GoogleRegisterRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.GoogleSignInRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth.GoogleSignInResponse;
import com.autolendio.autolendio_analytics.application.dto.auth.GoogleRegisterCommand;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailRegisteredWithGoogleException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleAccountMismatchException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleEmailNotVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignInDisabledException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignInRequiredException;
import com.autolendio.autolendio_analytics.domain.exception.auth.GoogleSignupExpiredException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidGoogleTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.GoogleSignInResult;
import com.autolendio.autolendio_analytics.domain.port.in.auth.GoogleSignInUseCase;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.LoginRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.RefreshTokenRequest;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidRefreshTokenException;
import com.autolendio.autolendio_analytics.domain.port.in.auth.AuthSessionUseCase;
import com.autolendio.autolendio_analytics.infrastructure.security.JwtAuthenticationFilter;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.RegisterRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.auth.ResetPasswordRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth.AuthResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.ErrorResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.auth.MessageResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.auth.AuthenticateUserCommand;
import com.autolendio.autolendio_analytics.application.dto.auth.ChangePasswordCommand;
import com.autolendio.autolendio_analytics.application.dto.auth.ForgotPasswordCommand;
import com.autolendio.autolendio_analytics.application.dto.auth.RegisterUserCommand;
import com.autolendio.autolendio_analytics.application.dto.auth.ResetPasswordCommand;
import com.autolendio.autolendio_analytics.application.dto.auth.VerifyEmailCommand;
import com.autolendio.autolendio_analytics.application.service.auth.AuthenticateUserService;
import com.autolendio.autolendio_analytics.application.service.auth.ChangePasswordService;
import com.autolendio.autolendio_analytics.application.service.auth.ForgotPasswordService;
import com.autolendio.autolendio_analytics.application.service.auth.RegisterUserService;
import com.autolendio.autolendio_analytics.application.service.auth.ResetPasswordService;
import com.autolendio.autolendio_analytics.application.service.auth.VerifyEmailService;
import com.autolendio.autolendio_analytics.domain.exception.auth.AuthenticationException;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyExistsException;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailAlreadyVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.EmailNotVerifiedException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidCurrentPasswordException;
import com.autolendio.autolendio_analytics.domain.exception.auth.InvalidOrExpiredTokenException;
import com.autolendio.autolendio_analytics.domain.model.auth.AuthResult;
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
    private final ForgotPasswordService forgotPasswordUseCase;
    private final ResetPasswordService resetPasswordUseCase;
    private final VerifyEmailService verifyEmailUseCase;
    private final GoogleSignInUseCase googleSignInUseCase;
    private final AuthSessionUseCase authSessionUseCase;

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        String ip = resolveClientIp(httpRequest);
        log.info("Register attempt: email={}, ip={}", request.email(), ip);
        try {
            registerUserUseCase.register(new RegisterUserCommand(
                    request.email(),
                    request.password(),
                    request.firstName(),
                    request.lastName(),
                    request.phoneOrNull(),
                    request.accountTypeOrDefault(),
                    request.officialDealerOrDefault(),
                    request.dealershipName(),
                    request.dealershipCity(),
                    request.storefrontUrlOrNull(),
                    request.companyNameOrNull(),
                    request.companyCityOrNull(),
                    request.companyEikOrNull(),
                    request.acceptedTermsVersion(),
                    request.marketingConsentOrDefault()
            ));
            log.info("Registration successful, verification email sent: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(new MessageResponse("Registration successful. Please check your email to verify your account."));
        } catch (EmailRegisteredWithGoogleException e) {
            log.warn("Registration failed - email belongs to a Google account: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("EMAIL_REGISTERED_WITH_GOOGLE",
                            "An account with this email already exists and signs in with Google"));
        } catch (EmailAlreadyExistsException e) {
            log.warn("Registration failed - email already exists: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("EMAIL_ALREADY_EXISTS", e.getMessage()));
        }
    }

    @GetMapping("/verify-email")
    public ResponseEntity<?> verifyEmail(@RequestParam("token") String token, HttpServletRequest httpRequest) {
        String ip = resolveClientIp(httpRequest);
        log.info("Email verification attempt: ip={}", ip);
        try {
            AuthResult result = verifyEmailUseCase.verifyEmail(new VerifyEmailCommand(token));
            log.info("Email verified: userId={}, ip={}", result.userId(), ip);
            return ResponseEntity.ok(AuthResponse.of(result));
        } catch (EmailAlreadyVerifiedException e) {
            log.info("Email verification link reused for an already verified account: ip={}", ip);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("EMAIL_ALREADY_VERIFIED", e.getMessage()));
        } catch (InvalidOrExpiredTokenException e) {
            log.warn("Email verification failed - invalid/expired token: ip={}", ip);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ErrorResponse.of("INVALID_OR_EXPIRED_TOKEN", e.getMessage()));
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

            return ResponseEntity.ok(AuthResponse.of(authResult));

        } catch (EmailNotVerifiedException e) {
            log.warn("Login failed - email not verified: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ErrorResponse.of("EMAIL_NOT_VERIFIED", e.getMessage()));
        } catch (GoogleSignInRequiredException e) {
            log.info("Login failed - account has no password, signs in with Google: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("GOOGLE_SIGN_IN_REQUIRED", e.getMessage()));
        } catch (AuthenticationException e) {
            log.warn("Login failed - invalid credentials: email={}, ip={}", request.email(), ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("AUTHENTICATION_ERROR", "Invalid email or password"));
        }
    }

    /**
     * "Continue with Google": signs in the matching account, or answers REGISTRATION_REQUIRED with
     * a signup token for {@link #googleRegister}. Used by both the sign-in and register screens.
     */
    @PostMapping("/google")
    public ResponseEntity<?> googleSignIn(@Valid @RequestBody GoogleSignInRequest request, HttpServletRequest httpRequest) {
        String ip = resolveClientIp(httpRequest);
        try {
            GoogleSignInResult result = googleSignInUseCase.signIn(request.credential());
            return switch (result) {
                case GoogleSignInResult.Authenticated(AuthResult auth, GoogleSignInResult.AccountLink link) -> {
                    log.info("Google sign-in successful: userId={}, link={}, ip={}", auth.userId(), link, ip);
                    yield ResponseEntity.ok(GoogleSignInResponse.authenticated(toResponse(auth), link));
                }
                case GoogleSignInResult.RegistrationRequired r -> {
                    log.info("Google sign-in needs registration: ip={}", ip);
                    yield ResponseEntity.ok(GoogleSignInResponse.registrationRequired(
                            r.signupToken(), r.email(), r.firstName(), r.lastName()));
                }
            };
        } catch (GoogleSignInDisabledException e) {
            log.warn("Google sign-in attempted but no client id is configured: ip={}", ip);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ErrorResponse.of("GOOGLE_SIGN_IN_DISABLED", e.getMessage()));
        } catch (GoogleEmailNotVerifiedException e) {
            log.warn("Google sign-in refused - Google has not verified the email: ip={}", ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("GOOGLE_EMAIL_NOT_VERIFIED", e.getMessage()));
        } catch (InvalidGoogleTokenException e) {
            log.warn("Google sign-in failed - token rejected: ip={}, reason={}", ip, e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("INVALID_GOOGLE_TOKEN", "Google sign-in failed, please try again"));
        } catch (GoogleAccountMismatchException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("GOOGLE_ACCOUNT_MISMATCH", e.getMessage()));
        }
    }

    @PostMapping("/google/register")
    public ResponseEntity<?> googleRegister(@Valid @RequestBody GoogleRegisterRequest request, HttpServletRequest httpRequest) {
        String ip = resolveClientIp(httpRequest);
        try {
            AuthResult result = googleSignInUseCase.register(new GoogleRegisterCommand(
                    request.signupToken(),
                    request.firstName().trim(),
                    request.lastName().trim(),
                    request.phoneOrNull(),
                    request.accountTypeOrDefault(),
                    request.officialDealerOrDefault(),
                    request.dealershipName(),
                    request.dealershipCity(),
                    request.storefrontUrlOrNull(),
                    request.companyNameOrNull(),
                    request.companyCityOrNull(),
                    request.companyEikOrNull(),
                    request.acceptedTermsVersion(),
                    request.marketingConsentOrDefault()
            ));
            log.info("Google registration successful: userId={}, ip={}", result.userId(), ip);
            return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(result));
        } catch (GoogleSignupExpiredException e) {
            log.warn("Google registration failed - signup token invalid/expired: ip={}", ip);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ErrorResponse.of("GOOGLE_SIGNUP_EXPIRED", e.getMessage()));
        } catch (EmailAlreadyExistsException e) {
            log.warn("Google registration failed - account already exists: ip={}", ip);
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(ErrorResponse.of("EMAIL_ALREADY_EXISTS", e.getMessage()));
        }
    }

    private static AuthResponse toResponse(AuthResult result) {
        return AuthResponse.of(result);
    }

    /**
     * Swaps a refresh token for a new access token and a new refresh token. The apps call it when
     * the access token runs out, so a session lasts as long as it is used. 401
     * INVALID_REFRESH_TOKEN means the session is over: sign in again.
     */
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@Valid @RequestBody RefreshTokenRequest request, HttpServletRequest httpRequest) {
        String ip = resolveClientIp(httpRequest);
        try {
            AuthResult result = authSessionUseCase.refresh(request.refreshToken());
            log.info("Session refreshed: userId={}, ip={}", result.userId(), ip);
            return ResponseEntity.ok(AuthResponse.of(result));
        } catch (InvalidRefreshTokenException e) {
            log.warn("Session refresh refused: reason={}, ip={}", e.getMessage(), ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("INVALID_REFRESH_TOKEN", "The session has ended, sign in again"));
        }
    }

    /** Ends the session the refresh token belongs to. Always 204: an unknown token is already signed out. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authSessionUseCase.signOut(request.refreshToken());
        return ResponseEntity.noContent().build();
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
            changePasswordUseCase.changePassword(new ChangePasswordCommand(
                    principal.getUserId(),
                    request.currentPassword(),
                    request.newPassword(),
                    (String) httpRequest.getAttribute(JwtAuthenticationFilter.SESSION_ID_ATTRIBUTE)
            ));
            log.info("Change-password successful: email={}, ip={}", principal.getEmail(), ip);
            return ResponseEntity.ok().build();
        } catch (InvalidCurrentPasswordException e) {
            log.warn("Change-password failed - wrong current password: email={}, ip={}", principal.getEmail(), ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("INVALID_CURRENT_PASSWORD", e.getMessage()));
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        log.info("Forgot-password request: ip={}", resolveClientIp(httpRequest));
        forgotPasswordUseCase.forgotPassword(new ForgotPasswordCommand(request.email()));
        return ResponseEntity.ok().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest httpRequest
    ) {
        String ip = resolveClientIp(httpRequest);
        log.info("Reset-password attempt: ip={}", ip);
        try {
            resetPasswordUseCase.resetPassword(new ResetPasswordCommand(request.token(), request.newPassword()));
            log.info("Reset-password successful: ip={}", ip);
            return ResponseEntity.ok().build();
        } catch (InvalidOrExpiredTokenException e) {
            log.warn("Reset-password failed - invalid/expired token: ip={}", ip);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ErrorResponse.of("INVALID_OR_EXPIRED_TOKEN", e.getMessage()));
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
