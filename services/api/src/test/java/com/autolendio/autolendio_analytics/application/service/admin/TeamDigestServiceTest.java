package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmContactSummary;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.model.system.TeamChatButton;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.system.TeamChatPort;
import com.autolendio.autolendio_analytics.infrastructure.security.SecurityProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TeamDigestServiceTest {

    /** 09:00 in Sofia (UTC+2 in December) on Wednesday 16 December. */
    private static final Clock NOW = Clock.fixed(Instant.parse("2026-12-16T07:00:00Z"), ZoneOffset.UTC);
    private static final Instant TODAY_START = Instant.parse("2026-12-15T22:00:00Z");
    private static final Instant WINDOW_START = Instant.parse("2026-12-01T22:00:00Z");

    private final UserQueryPort userQueryPort = mock(UserQueryPort.class);
    private final CrmNoteQueryPort crmNoteQueryPort = mock(CrmNoteQueryPort.class);
    private final TeamChatPort teamChat = mock(TeamChatPort.class);
    private final TeamDigestService service = new TeamDigestService(userQueryPort, crmNoteQueryPort, teamChat,
            new SecurityProperties(Set.of("admin@autolensio.com")), 14, NOW);

    @BeforeEach
    void configured() {
        when(teamChat.isConfigured()).thenReturn(true);
        when(crmNoteQueryPort.summarizeAll()).thenReturn(List.of());
    }

    @Test
    void sendsNothingAndReadsNothingWithoutTelegram() {
        when(teamChat.isConfigured()).thenReturn(false);

        service.sendDailyDigest();

        verifyNoInteractions(userQueryPort, crmNoteQueryPort);
        verify(teamChat, never()).post(anyString(), anyList());
    }

    @Test
    void staysQuietOnADayWithNothingToReport() {
        when(userQueryPort.findCreatedBetween(WINDOW_START, TODAY_START)).thenReturn(List.of());

        service.sendDailyDigest();

        verify(teamChat, never()).post(anyString(), anyList());
    }

    @Test
    void countsYesterdayAndListsEveryoneNotYetContacted() {
        User newDealer = dealer("u-new", "Иван", "2026-12-15T08:30:00Z").toBuilder()
                .phone("+359888123456").officialDealer(true).dealershipName("Auto <X> & Co").dealershipCity("София")
                .pendingStorefrontUrl("https://autox.mobile.bg/").build();
        User newCarrier = carrier("u-carrier", "Мария", "2026-12-15T10:00:00Z");
        User olderNoted = dealer("u-noted", "Петър", "2026-12-10T09:00:00Z").toBuilder()
                .emailVerified(true).storefrontUrl("https://www.cars.mobile.bg").build();
        User olderCalled = dealer("u-called", "Георги", "2026-12-09T09:00:00Z");
        User admin = dealer("u-admin", "Админ", "2026-12-15T09:00:00Z").toBuilder()
                .email(new User.Email("Admin@autolensio.com")).build();
        when(userQueryPort.findCreatedBetween(WINDOW_START, TODAY_START))
                .thenReturn(List.of(olderCalled, olderNoted, newDealer, admin, newCarrier));
        when(crmNoteQueryPort.summarizeAll()).thenReturn(List.of(
                new CrmContactSummary("u-noted", 1, null, Instant.parse("2026-12-11T09:00:00Z")),
                new CrmContactSummary("u-called", 2, LocalDate.parse("2026-12-12"), Instant.parse("2026-12-12T09:00:00Z"))));

        String text = posted();

        assertTrue(text.startsWith("<b>Дневен отчет · 16.12.2026</b>"), text);
        assertTrue(text.contains("Регистрации вчера (15.12): <b>2</b> · 1 автокъща, 1 превозвач"), text);
        assertTrue(text.contains("<b>За контакт: 3</b>"), text);
        assertTrue(text.contains("🆕 <b>Иван Тестов</b> · автокъща · Auto &lt;X&gt; &amp; Co, София\n"
                + "📞 +359888123456 · u-new@example.com\n"
                + "регистриран вчера · имейлът не е потвърден · магазин autox.mobile.bg, още не е свързан"), text);
        assertTrue(text.contains("🆕 <b>Мария Тестов</b> · превозвач · Транс ЕООД, Пловдив\n📞 без телефон"), text);
        assertTrue(text.contains("<b>Петър Тестов</b> · автокъща\n"), text);
        assertTrue(text.contains("регистриран на 10.12 (преди 6 дни) · магазин cars.mobile.bg е свързан"
                + " · има бележки в CRM, но без контакт"), text);
        assertFalse(text.contains("Георги"), "a contacted account leaves the list");
        assertFalse(text.contains("Админ"), "admin accounts are not leads");
        assertTrue(text.indexOf("Петър") < text.indexOf("Иван"), "longest waiting first");
        assertEquals(List.of(
                new TeamChatButton("✅ Потърсен · Петър Тестов", "contacted:u-noted"),
                new TeamChatButton("✅ Потърсен · Иван Тестов", "contacted:u-new"),
                new TeamChatButton("✅ Потърсен · Мария Тестов", "contacted:u-carrier")), buttons.getValue(),
                "one button per account still to contact, in the list's order");
    }

    @Test
    void anIdTooLongForAButtonIsListedWithoutOne() {
        when(userQueryPort.findCreatedBetween(WINDOW_START, TODAY_START))
                .thenReturn(List.of(dealer("u-" + "x".repeat(60), "Петър", "2026-12-10T09:00:00Z")));

        String text = posted();

        assertTrue(text.contains("<b>Петър Тестов</b>"), text);
        assertEquals(List.of(), buttons.getValue());
    }

    @Test
    void reportsYesterdaysRegistrationsWithNoButtonsWhenEveryoneIsContacted() {
        when(userQueryPort.findCreatedBetween(WINDOW_START, TODAY_START))
                .thenReturn(List.of(dealer("u-1", "Иван", "2026-12-15T09:00:00Z")));
        when(crmNoteQueryPort.summarizeAll()).thenReturn(List.of(
                new CrmContactSummary("u-1", 1, LocalDate.parse("2026-12-15"), Instant.parse("2026-12-15T12:00:00Z"))));

        posted();

        assertEquals(List.of(), buttons.getValue());
    }

    @Test
    void stillPostsWhenNobodyRegisteredButSomeoneWaits() {
        when(userQueryPort.findCreatedBetween(WINDOW_START, TODAY_START))
                .thenReturn(List.of(dealer("u-1", "Петър", "2026-12-08T09:00:00Z")));

        String text = posted();

        assertTrue(text.contains("Регистрации вчера (15.12): <b>0</b>\n\n<b>За контакт: 1</b>"), text);
        assertFalse(text.contains("🆕"), text);
    }

    @Test
    void reportsYesterdaysRegistrationsEvenWhenAllAreContacted() {
        when(userQueryPort.findCreatedBetween(WINDOW_START, TODAY_START))
                .thenReturn(List.of(dealer("u-1", "Иван", "2026-12-15T09:00:00Z")));
        when(crmNoteQueryPort.summarizeAll()).thenReturn(List.of(
                new CrmContactSummary("u-1", 1, LocalDate.parse("2026-12-15"), Instant.parse("2026-12-15T12:00:00Z"))));

        String text = posted();

        assertTrue(text.contains("Регистрации вчера (15.12): <b>1</b> · 1 автокъща"), text);
        assertTrue(text.endsWith("Всички нови профили от последните 14 дни са потърсени."), text);
    }

    @Test
    void yesterdayIsTheSofiaCalendarDay() {
        // 23:30 Sofia on the 14th is 21:30 UTC: the day before yesterday, however close to midnight.
        User lateOnThe14th = dealer("u-1", "Петър", "2026-12-14T21:30:00Z");
        when(userQueryPort.findCreatedBetween(WINDOW_START, TODAY_START)).thenReturn(List.of(lateOnThe14th));

        String text = posted();

        assertTrue(text.contains("Регистрации вчера (15.12): <b>0</b>"), text);
        assertTrue(text.contains("регистриран на 14.12 (преди 2 дни)"), text);
    }

    @SuppressWarnings("unchecked")
    private final ArgumentCaptor<List<TeamChatButton>> buttons = ArgumentCaptor.forClass(List.class);

    private String posted() {
        service.sendDailyDigest();
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(teamChat).post(text.capture(), buttons.capture());
        return text.getValue();
    }

    private static User dealer(String id, String firstName, String createdAt) {
        return User.builder()
                .id(new User.UserId(id)).email(new User.Email(id + "@example.com"))
                .firstName(firstName).lastName("Тестов")
                .accountType(User.AccountType.DEALER)
                .createdAt(Instant.parse(createdAt))
                .build();
    }

    private static User carrier(String id, String firstName, String createdAt) {
        return dealer(id, firstName, createdAt).toBuilder()
                .accountType(User.AccountType.CARRIER)
                .companyName("Транс ЕООД").companyCity("Пловдив")
                .emailVerified(true)
                .build();
    }
}
