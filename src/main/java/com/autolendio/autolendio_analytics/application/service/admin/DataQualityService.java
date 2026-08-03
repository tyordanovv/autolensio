package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.dealer.RepostRateView;
import com.autolendio.autolendio_analytics.domain.port.in.admin.DataQualityUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.RepostRateQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Puts a number on the known caveat behind every sold-side statistic: dealers delete and repost
 * listings to bump them, so an unknown share of "sold" rows are not sales. Days-to-sell is the
 * product's core claim, so this is measured rather than assumed.
 */
@Service
@Slf4j
public class DataQualityService implements DataQualityUseCase {

    private static final int MAX_WINDOW_DAYS = 365;

    private final RepostRateQueryPort repostRateQueryPort;

    /** How long after a delist a new listing can appear and still read as the same car re-posted. */
    private final int maxGapDays;
    /** Odometer drift tolerated between a listing and its suspected repost. */
    private final int kmTolerance;
    /** Fractional price band within which the repost is treated as the same asking price. */
    private final double pricePct;

    public DataQualityService(
            RepostRateQueryPort repostRateQueryPort,
            @Value("${analytics.repost-detection.max-gap-days:14}") int maxGapDays,
            @Value("${analytics.repost-detection.km-tolerance:2000}") int kmTolerance,
            @Value("${analytics.repost-detection.price-pct:0.05}") double pricePct) {
        this.repostRateQueryPort = repostRateQueryPort;
        this.maxGapDays = maxGapDays;
        this.kmTolerance = kmTolerance;
        this.pricePct = pricePct;
    }

    @Override
    public RepostRateView repostRate(int windowDays) {
        int window = Math.clamp(windowDays, 1, MAX_WINDOW_DAYS);

        RepostRateView view = repostRateQueryPort.measure(window, maxGapDays, kmTolerance, pricePct);

        log.info("Repost rate over {} days: {}/{} sold rows matched on spec ({}%), {} also on dealer ({}%)",
                window, view.specMatched(), view.soldRows(), view.specMatchedPct(),
                view.dealerMatched(), view.dealerMatchedPct());

        return view;
    }
}
