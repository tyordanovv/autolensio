package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TeamChatContactServiceTest {

    /** 11:00 in Sofia on 16 December. */
    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-16T09:00:00Z"), ZoneOffset.UTC);

    private final UserQueryPort users = mock(UserQueryPort.class);
    private final CrmNoteQueryPort notes = mock(CrmNoteQueryPort.class);
    private final CrmNoteCommandPort saved = mock(CrmNoteCommandPort.class);
    private final TeamChatContactService service = new TeamChatContactService(users, notes, saved,
            new SecurityProperties(new LinkedHashSet<>(List.of("nobody@autolensio.com", "boss@autolensio.com"))), NOW);

    @BeforeEach
    void accounts() {
        when(users.findById("u-1")).thenReturn(Optional.of(user("u-1", "Иван", "ivan@example.com")));
        when(users.findByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(users.findByEmailIgnoreCase("boss@autolensio.com"))
                .thenReturn(Optional.of(user("admin-1", "Шеф", "boss@autolensio.com")));
        when(notes.findByUserId("u-1")).thenReturn(List.of());
    }

    @Test
    void aPressRecordsTodaysContactInTheFirstAdminsNameAndSaysWhoPressed() {
        TeamChatContactService.Outcome outcome = service.press("contacted:u-1", "Тихомир Й.");

        ArgumentCaptor<CrmNote> note = ArgumentCaptor.forClass(CrmNote.class);
        verify(saved).save(note.capture());
        assertEquals("u-1", note.getValue().getUserId());
        assertEquals("admin-1", note.getValue().getAuthorUserId(), "the first admin email that has an account");
        assertEquals(LocalDate.parse("2026-12-16"), note.getValue().getContactedOn());
        assertEquals("Потърсен. Отбелязано в Telegram от Тихомир Й.", note.getValue().getNote());
        assertEquals("✅ Иван Тестов е отбелязан като потърсен.", outcome.notice());
        assertEquals(new TeamChatButton("✔ Иван Тестов · Тихомир Й.", "done:u-1"), outcome.replacement());
    }

    @Test
    void someoneAlreadyContactedIsNotRecordedTwice() {
        when(notes.findByUserId("u-1")).thenReturn(List.of(
                CrmNote.create("u-1", "admin-1", "обадих се", LocalDate.parse("2026-12-14")),
                CrmNote.create("u-1", "admin-1", "само бележка", null)));

        TeamChatContactService.Outcome outcome = service.press("contacted:u-1", "Тихомир");

        verify(saved, never()).save(any());
        assertEquals("Иван Тестов вече е потърсен на 14.12.", outcome.notice());
        assertEquals("done:u-1", outcome.replacement().data());
    }

    @Test
    void aDeletedAccountTurnsTheButtonOff() {
        TeamChatContactService.Outcome outcome = service.press("contacted:gone", "Тихомир");

        verify(saved, never()).save(any());
        assertEquals("Профилът вече не съществува.", outcome.notice());
        assertEquals("done:gone", outcome.replacement().data());
    }

    @Test
    void withoutAnAdminAccountNothingIsRecordedAndTheButtonStays() {
        when(users.findByEmailIgnoreCase("boss@autolensio.com")).thenReturn(Optional.empty());

        TeamChatContactService.Outcome outcome = service.press("contacted:u-1", "Тихомир");

        verify(saved, never()).save(any());
        assertTrue(outcome.notice().contains("админ панела"), outcome.notice());
        assertNull(outcome.replacement());
    }

    @Test
    void aDoneOrUnknownButtonChangesNothing() {
        assertNull(service.press("done:u-1", "Тихомир").replacement());
        assertNull(service.press("something-else", "Тихомир").replacement());
        verify(saved, never()).save(any());
    }

    @Test
    void theDigestButtonCarriesTheAccountAndFitsTelegramsLimit() {
        assertEquals(Optional.of(new TeamChatButton("✅ Потърсен · Иван Тестов", "contacted:u-1")),
                TeamChatContactService.button(user("u-1", "Иван", "ivan@example.com")));
        assertEquals(Optional.empty(), TeamChatContactService.button(user("u-" + "x".repeat(60), "Иван", "x@example.com")));
        String label = TeamChatContactService.button(user("u-2", "Я".repeat(80), "y@example.com")).orElseThrow().label();
        assertTrue(label.length() <= 60 && label.endsWith("…"), label);
    }

    private static User user(String id, String firstName, String email) {
        return User.builder()
                .id(new User.UserId(id)).email(new User.Email(email))
                .firstName(firstName).lastName("Тестов")
                .accountType(User.AccountType.DEALER)
                .createdAt(Instant.parse("2026-12-10T09:00:00Z"))
                .build();
    }
}
