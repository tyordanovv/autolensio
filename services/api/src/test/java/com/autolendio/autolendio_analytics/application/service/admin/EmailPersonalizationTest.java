package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.auth.User;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmailPersonalizationTest {

    private static final String VALID_HASH = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private static User user(String first, String last) {
        return User.builder()
                .id(new User.UserId("u-1"))
                .email(new User.Email("ivan@example.com"))
                .firstName(first)
                .lastName(last)
                .passwordHash(new User.PasswordHash(VALID_HASH))
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    @Test
    void substitutesKnownPlaceholders() {
        String out = EmailPersonalization.text(
                "Hi {{firstName}} {{ lastName }} <{{email}}> / {{fullName}}", user("Ivan", "Petrov"));
        assertEquals("Hi Ivan Petrov <ivan@example.com> / Ivan Petrov", out);
    }

    @Test
    void usesFallbackWhenValueMissing() {
        assertEquals("Здравейте, колега!",
                EmailPersonalization.text("Здравейте, {{firstName|колега}}!", user(null, "Petrov")));
        assertEquals("Hi !", EmailPersonalization.text("Hi {{firstName}}!", user("  ", null)));
    }

    @Test
    void escapesValuesInHtmlButNotTheTemplate() {
        assertEquals("<p>Hi &lt;b&gt;Ivan&lt;/b&gt;</p>",
                EmailPersonalization.html("<p>Hi {{firstName}}</p>", user("<b>Ivan</b>", null)));
    }

    @Test
    void leavesUnknownPlaceholdersAndNullUserAlone() {
        assertEquals("{{phone}} x", EmailPersonalization.text("{{phone}} {{firstName|x}}", null));
    }
}
