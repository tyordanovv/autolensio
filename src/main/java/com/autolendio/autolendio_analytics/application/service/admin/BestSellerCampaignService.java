package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailCommand;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;
import com.autolendio.autolendio_analytics.application.dto.bestseller.FastestMoverStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.LongStayerStory;
import com.autolendio.autolendio_analytics.application.dto.bestseller.SendCampaignCommand;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates;
import com.autolendio.autolendio_analytics.application.email.BestSellerEmailTemplates.CampaignContent;
import com.autolendio.autolendio_analytics.application.email.MarketSignalsEmailTemplates;
import com.autolendio.autolendio_analytics.domain.model.admin.BestSellerCampaign;
import com.autolendio.autolendio_analytics.domain.model.admin.CampaignKind;
import com.autolendio.autolendio_analytics.domain.port.in.govdata.MarketSignalsUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.admin.AdminEmailUseCase;
import com.autolendio.autolendio_analytics.domain.port.in.admin.BestSellerCampaignUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerCampaignCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerCampaignQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.BestSellerRankingQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class BestSellerCampaignService implements BestSellerCampaignUseCase {

    private final BestSellerRankingQueryPort rankingQueryPort;
    private final BestSellerEmailTemplates emailTemplates;
    private final BestSellerCampaignCommandPort commandPort;
    private final BestSellerCampaignQueryPort queryPort;
    private final AdminEmailUseCase adminEmailUseCase;
    private final MarketSignalsUseCase marketSignals;
    private final MarketSignalsEmailTemplates marketSignalsTemplates;

    @Override
    public BestSellerCampaign generateForCurrentMonth() {
        String period = previousMonthPeriod();
        return queryPort.findByKindAndPeriod(CampaignKind.MARKET_MOVERS, period)
                .map(existing -> {
                    log.info("Best-seller campaign for {} already exists ({}), skipping auto-generate",
                            period, existing.getStatus());
                    return existing;
                })
                .orElseGet(() -> {
                    CampaignContent content = renderContent(CampaignKind.MARKET_MOVERS, period);
                    BestSellerCampaign campaign = BestSellerCampaign.create(
                            period, content.subject(), content.html());
                    commandPort.save(campaign);
                    log.info("Generated best-seller campaign draft for {}", period);
                    return campaign;
                });
    }

    @Override
    public BestSellerCampaign regenerate(String campaignId) {
        BestSellerCampaign existing = getById(campaignId);
        existing.assertDraft();
        CampaignContent content = renderContent(existing.getKind(), existing.getPeriod());
        BestSellerCampaign updated = existing.withContent(content.subject(), content.html());
        commandPort.save(updated);
        log.info("Regenerated best-seller campaign {} ({})", campaignId, existing.getPeriod());
        return updated;
    }

    @Override
    public BestSellerCampaign updateContent(String campaignId, String subject, String bodyHtml) {
        BestSellerCampaign existing = getById(campaignId);
        BestSellerCampaign updated = existing.withContent(subject, bodyHtml);
        commandPort.save(updated);
        return updated;
    }

    @Override
    public BestSellerCampaign getById(String campaignId) {
        return queryPort.findById(campaignId)
                .orElseThrow(() -> new NotFoundException("Campaign not found: " + campaignId));
    }

    @Override
    public List<BestSellerCampaign> list() {
        return queryPort.findAllOrderByPeriodDesc();
    }

    @Override
    public SendAdminEmailResult send(String campaignId, SendCampaignCommand command) {
        BestSellerCampaign campaign = getById(campaignId);
        campaign.assertDraft();

        SendAdminEmailResult result = adminEmailUseCase.send(SendAdminEmailCommand.builder()
                .subject(campaign.getSubject())
                .htmlBody(campaign.getBodyHtml())
                .recipientUserIds(command.recipientUserIds())
                .sendToAllActive(command.sendToAllActive())
                .dealersOnly(true)
                .sentByUserId(command.sentByUserId())
                .build());

        commandPort.save(campaign.markSent(result.emailId()));
        log.info("Sent best-seller campaign {} ({}) to {} recipients via admin email {}",
                campaignId, campaign.getPeriod(), result.recipientCount(), result.emailId());
        return result;
    }

    @Override
    public void delete(String campaignId) {
        BestSellerCampaign campaign = getById(campaignId);
        campaign.assertDraft();
        commandPort.deleteById(campaignId);
        log.info("Deleted best-seller campaign draft {} ({})", campaignId, campaign.getPeriod());
    }

    @Override
    public BestSellerCampaign generateMarketSignalsDraft(LocalDate runAsOf) {
        String period = YearMonth.from(runAsOf).toString();
        return queryPort.findByKindAndPeriod(CampaignKind.MARKET_SIGNALS, period)
                .orElseGet(() -> {
                    CampaignContent content = renderContent(CampaignKind.MARKET_SIGNALS, period);
                    BestSellerCampaign campaign = BestSellerCampaign.create(
                            CampaignKind.MARKET_SIGNALS, period, content.subject(), content.html());
                    commandPort.save(campaign);
                    log.info("Generated market-signals campaign draft for {}", period);
                    return campaign;
                });
    }

    private CampaignContent renderContent(CampaignKind kind, String period) {
        if (kind == CampaignKind.MARKET_SIGNALS) {
            return marketSignalsTemplates.render(period, marketSignals.signals());
        }
        Optional<FastestMoverStory> fastest = rankingQueryPort.findFastestMover();
        Optional<LongStayerStory> stayer = rankingQueryPort.findLongestStayer();
        return emailTemplates.render(period, fastest, stayer);
    }

    /** The job runs on the 1st, reporting on the month that just ended. */
    private static String previousMonthPeriod() {
        return YearMonth.now().minusMonths(1).toString();
    }
}
