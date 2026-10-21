package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailCommand;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;
import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.SendCampaignCommand;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates.CampaignContent;
import com.autolendio.autolendio_analytics.domain.exception.admin.CampaignNotDraftException;
import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignKind;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignStatus;
import com.autolendio.autolendio_analytics.application.email.MarketSignalsEmailTemplates;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketSignalsUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.admin.AdminEmailUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerCampaignCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerCampaignQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerRankingQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BestSellerCampaignServiceTest {

    @Mock private BestSellerRankingQueryPort rankingQueryPort;
    @Mock private BestSellerEmailTemplates emailTemplates;
    @Mock private BestSellerCampaignCommandPort commandPort;
    @Mock private BestSellerCampaignQueryPort queryPort;
    @Mock private AdminEmailUseCase adminEmailUseCase;
    @Mock private MarketSignalsUseCase marketSignals;
    @Mock private MarketSignalsEmailTemplates marketSignalsTemplates;

    @InjectMocks private BestSellerCampaignService service;

    private static final String PERIOD = YearMonth.now().minusMonths(1).toString();

    private static BestSellerCampaign draft(String id) {
        return BestSellerCampaign.create(PERIOD, "Old subject", "<p>old</p>").toBuilder()
                .id(id)
                .build();
    }

    private static BestSellerCampaign sent(String id) {
        return draft(id).markSent("admin-email-1");
    }

    @Test
    void generateForCurrentMonthCreatesDraftWhenNoneExistsForPeriod() {
        when(queryPort.findByKindAndPeriod(CampaignKind.MARKET_MOVERS, PERIOD)).thenReturn(Optional.empty());
        when(rankingQueryPort.findFastestMover()).thenReturn(Optional.of(
                FastestMoverStory.builder().make("VW").model("Golf").generation("Mk7")
                        .medianDaysToSell(9).soldCount(12).build()));
        when(rankingQueryPort.findLongestStayer()).thenReturn(Optional.empty());
        when(emailTemplates.render(eq(PERIOD), any(), any()))
                .thenReturn(new CampaignContent("Best sellers subject", "<html>body</html>"));

        BestSellerCampaign campaign = service.generateForCurrentMonth();

        assertEquals(PERIOD, campaign.getPeriod());
        assertEquals(CampaignStatus.DRAFT, campaign.getStatus());
        assertEquals("Best sellers subject", campaign.getSubject());
        assertEquals("<html>body</html>", campaign.getBodyHtml());

        ArgumentCaptor<BestSellerCampaign> captor = ArgumentCaptor.forClass(BestSellerCampaign.class);
        verify(commandPort).save(captor.capture());
        assertEquals(campaign.getId(), captor.getValue().getId());
    }

    @Test
    void generateForCurrentMonthSkipsWhenCampaignAlreadyExistsForPeriod() {
        BestSellerCampaign existing = draft("existing-id");
        when(queryPort.findByKindAndPeriod(CampaignKind.MARKET_MOVERS, PERIOD)).thenReturn(Optional.of(existing));

        BestSellerCampaign result = service.generateForCurrentMonth();

        assertEquals("existing-id", result.getId());
        verifyNoInteractions(rankingQueryPort, emailTemplates, commandPort);
    }

    @Test
    void marketSignalsDraftIsCreatedOncePerMonthOfTheRun() {
        when(queryPort.findByKindAndPeriod(CampaignKind.MARKET_SIGNALS, "2026-10")).thenReturn(Optional.empty());
        when(marketSignalsTemplates.render(eq("2026-10"), any()))
                .thenReturn(new CampaignContent("Пазарни сигнали", "<p>signals</p>"));

        BestSellerCampaign campaign = service.generateMarketSignalsDraft(java.time.LocalDate.of(2026, 10, 21));

        assertEquals(CampaignKind.MARKET_SIGNALS, campaign.getKind());
        assertEquals("2026-10", campaign.getPeriod());
        assertEquals(CampaignStatus.DRAFT, campaign.getStatus());
        verify(commandPort).save(campaign);
        verifyNoInteractions(rankingQueryPort, emailTemplates);
    }

    @Test
    void marketSignalsDraftLeavesAnExistingOneAlone() {
        BestSellerCampaign existing = BestSellerCampaign.create(CampaignKind.MARKET_SIGNALS, "2026-10", "s", "<p>x</p>");
        when(queryPort.findByKindAndPeriod(CampaignKind.MARKET_SIGNALS, "2026-10")).thenReturn(Optional.of(existing));

        assertEquals(existing.getId(), service.generateMarketSignalsDraft(java.time.LocalDate.of(2026, 10, 2)).getId());
        verifyNoInteractions(commandPort, marketSignalsTemplates);
    }

    @Test
    void regenerateRerendersContentForDraftCampaign() {
        BestSellerCampaign existing = draft("c-1");
        when(queryPort.findById("c-1")).thenReturn(Optional.of(existing));
        when(rankingQueryPort.findFastestMover()).thenReturn(Optional.empty());
        when(rankingQueryPort.findLongestStayer()).thenReturn(Optional.empty());
        when(emailTemplates.render(eq(PERIOD), any(), any()))
                .thenReturn(new CampaignContent("Fresh subject", "<html>fresh</html>"));

        BestSellerCampaign updated = service.regenerate("c-1");

        assertEquals("Fresh subject", updated.getSubject());
        assertEquals("<html>fresh</html>", updated.getBodyHtml());
        verify(commandPort).save(updated);
    }

    @Test
    void regenerateRejectsAlreadySentCampaign() {
        BestSellerCampaign existing = sent("c-1");
        when(queryPort.findById("c-1")).thenReturn(Optional.of(existing));

        assertThrows(CampaignNotDraftException.class, () -> service.regenerate("c-1"));
        verifyNoInteractions(commandPort);
    }

    @Test
    void updateContentEditsDraftCampaign() {
        BestSellerCampaign existing = draft("c-1");
        when(queryPort.findById("c-1")).thenReturn(Optional.of(existing));

        BestSellerCampaign updated = service.updateContent("c-1", "Manual subject", "<p>manual</p>");

        assertEquals("Manual subject", updated.getSubject());
        assertEquals("<p>manual</p>", updated.getBodyHtml());
        verify(commandPort).save(updated);
    }

    @Test
    void updateContentRejectsAlreadySentCampaign() {
        when(queryPort.findById("c-1")).thenReturn(Optional.of(sent("c-1")));

        assertThrows(CampaignNotDraftException.class,
                () -> service.updateContent("c-1", "x", "y"));
    }

    @Test
    void getByIdThrowsNotFoundForUnknownId() {
        when(queryPort.findById("missing")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getById("missing"));
    }

    @Test
    void listDelegatesToQueryPort() {
        List<BestSellerCampaign> campaigns = List.of(draft("c-1"), draft("c-2"));
        when(queryPort.findAllOrderByPeriodDesc()).thenReturn(campaigns);

        assertEquals(campaigns, service.list());
    }

    @Test
    void sendDispatchesViaAdminEmailUseCaseAndMarksCampaignSent() {
        BestSellerCampaign existing = draft("c-1").withContent("Real subject", "<p>real</p>");
        when(queryPort.findById("c-1")).thenReturn(Optional.of(existing));
        when(adminEmailUseCase.send(any(SendAdminEmailCommand.class)))
                .thenReturn(new SendAdminEmailResult("admin-email-9", 42));

        SendAdminEmailResult result = service.send("c-1", SendCampaignCommand.builder()
                .sendToAllActive(true)
                .sentByUserId("admin-1")
                .build());

        assertEquals("admin-email-9", result.emailId());
        assertEquals(42, result.recipientCount());

        ArgumentCaptor<SendAdminEmailCommand> commandCaptor = ArgumentCaptor.forClass(SendAdminEmailCommand.class);
        verify(adminEmailUseCase).send(commandCaptor.capture());
        SendAdminEmailCommand sentCommand = commandCaptor.getValue();
        assertEquals("Real subject", sentCommand.subject());
        assertEquals("<p>real</p>", sentCommand.htmlBody());
        assertTrue(sentCommand.sendToAllActive());
        assertEquals("admin-1", sentCommand.sentByUserId());

        ArgumentCaptor<BestSellerCampaign> savedCaptor = ArgumentCaptor.forClass(BestSellerCampaign.class);
        verify(commandPort).save(savedCaptor.capture());
        assertEquals(CampaignStatus.SENT, savedCaptor.getValue().getStatus());
        assertEquals("admin-email-9", savedCaptor.getValue().getSentAdminEmailId());
    }

    @Test
    void sendRejectsAlreadySentCampaignWithoutDispatching() {
        when(queryPort.findById("c-1")).thenReturn(Optional.of(sent("c-1")));

        assertThrows(CampaignNotDraftException.class, () -> service.send("c-1", SendCampaignCommand.builder()
                .sendToAllActive(true)
                .sentByUserId("admin-1")
                .build()));

        verifyNoInteractions(adminEmailUseCase);
        verify(commandPort, never()).save(any());
    }

    @Test
    void deleteRemovesDraftCampaign() {
        when(queryPort.findById("c-1")).thenReturn(Optional.of(draft("c-1")));

        service.delete("c-1");

        verify(commandPort).deleteById("c-1");
    }

    @Test
    void deleteRejectsAlreadySentCampaignWithoutDeleting() {
        when(queryPort.findById("c-1")).thenReturn(Optional.of(sent("c-1")));

        assertThrows(CampaignNotDraftException.class, () -> service.delete("c-1"));
        verify(commandPort, never()).deleteById(any());
    }
}
