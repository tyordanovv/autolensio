package com.autolendio.autolendio_analytics.domain.model;

import lombok.Builder;
import lombok.Getter;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class User {
    private final UserId id;
    private final Email email;
    private final String firstName;
    private final String lastName;
    private final PasswordHash passwordHash;
    private final boolean emailVerified;
    private final boolean isActive;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant lastLoginAt;

    public static User create(String email, String passwordHash, String firstName, String lastName) {
        return User.builder()
                .id(UserId.generate())
                .email(new Email(email))
                .firstName(firstName)
                .lastName(lastName)
                .passwordHash(new PasswordHash(passwordHash))
                .emailVerified(false)
                .isActive(false)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    // Business methods
    public boolean isPasswordValid(String rawPassword, PasswordEncoder passwordEncoder) {
        return passwordEncoder.matches(rawPassword, passwordHash.value);
    }

    public User withNewPassword(String newPasswordHash) {
        return User.builder()
                .id(this.id)
                .email(this.email)
                .firstName(this.firstName)
                .lastName(this.lastName)
                .passwordHash(new PasswordHash(newPasswordHash))
                .emailVerified(this.emailVerified)
                .isActive(this.isActive)
                .createdAt(this.createdAt)
                .updatedAt(Instant.now())
                .lastLoginAt(this.lastLoginAt)
                .build();
    }

    public User withEmailVerified() {
        return User.builder()
                .id(this.id)
                .email(this.email)
                .firstName(this.firstName)
                .lastName(this.lastName)
                .passwordHash(this.passwordHash)
                .emailVerified(true)
                .isActive(true)
                .createdAt(this.createdAt)
                .updatedAt(Instant.now())
                .lastLoginAt(this.lastLoginAt)
                .build();
    }

    public User withLastLogin() {
        return User.builder()
                .id(this.id)
                .email(this.email)
                .firstName(this.firstName)
                .lastName(this.lastName)
                .passwordHash(this.passwordHash)
                .emailVerified(this.emailVerified)
                .isActive(this.isActive)
                .createdAt(this.createdAt)
                .updatedAt(this.updatedAt)
                .lastLoginAt(Instant.now())
                .build();
    }

    // Value objects for type safety
    public record UserId(String value) {
        public static UserId generate() {
            return new UserId(UUID.randomUUID().toString());
        }

        public static UserId fromString(String value) {
            return new UserId(value);
        }
    }

    public record Email(String value) {
        public Email {
            if (value == null || !value.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                throw new IllegalArgumentException("Invalid email address");
            }
        }
    }

    public record PasswordHash(String value) {
        public PasswordHash {
            if (value == null || value.length() < 60) {
                throw new IllegalArgumentException("Invalid password hash");
            }
        }
    }
}