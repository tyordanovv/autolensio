package com.autolendio.autolendio_analytics.domain.model;

import lombok.Builder;
import lombok.Getter;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.UUID;

@Getter
@Builder(toBuilder = true)
public class User {

    /** The platform currently operates in Bulgaria only — every registration is stamped BG. */
    public static final String DEFAULT_COUNTRY = "BG";

    private final UserId id;
    private final Email email;
    private final String firstName;
    private final String lastName;
    private final PasswordHash passwordHash;
    private final String phone;
    private final String country;
    private final boolean officialDealer;
    private final String dealershipName;
    private final String dealershipCity;
    private final boolean emailVerified;
    private final boolean isActive;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Instant lastLoginAt;

    public static User create(String email,
                              String passwordHash,
                              String firstName,
                              String lastName,
                              String phone,
                              boolean officialDealer,
                              String dealershipName,
                              String dealershipCity) {
        return User.builder()
                .id(UserId.generate())
                .email(new Email(email))
                .firstName(firstName)
                .lastName(lastName)
                .passwordHash(new PasswordHash(passwordHash))
                .phone(phone)
                .country(DEFAULT_COUNTRY)
                .officialDealer(officialDealer)
                .dealershipName(dealershipName)
                .dealershipCity(dealershipCity)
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
        return toBuilder()
                .passwordHash(new PasswordHash(newPasswordHash))
                .updatedAt(Instant.now())
                .build();
    }

    public User withEmailVerified() {
        return toBuilder()
                .emailVerified(true)
                .isActive(true)
                .updatedAt(Instant.now())
                .build();
    }

    public User withLastLogin() {
        return toBuilder()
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
