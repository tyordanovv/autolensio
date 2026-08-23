package com.autolendio.autolendio_analytics.application.dto.dealer;

import com.autolendio.autolendio_analytics.application.comparables.ComparableScope;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketAging;
import com.autolendio.autolendio_analytics.application.dto.comparables.MarketPriceBand;
import com.autolendio.autolendio_analytics.application.dto.model.CarOfferFilterQuery;
import com.autolendio.autolendio_analytics.domain.model.analytics.Confidence;
import lombok.Builder;

import java.math.BigDecimal;

/**
 * One garage car measured against its own slice of the market — the "verdict" that turns the
 * garage from a list into an operations screen.
 *
 * <p>Every number here is derived from the same comparables the analytics detail page would
 * show for {@link #sliceFilter}, which is exactly why that filter is part of the payload: the
 * client builds the drill-down link from it, so following the link can never land the dealer
 * on a wider or narrower population than the verdict was computed over.
 *
 * @param source        which garage table the car came from
 * @param itemId        id within that table
 * @param scope         how wide the comparables net had to be cast; null when nothing was resolvable
 * @param verdict       the headline call on the asking price
 * @param askingPrice   what the dealer is asking today; null for a manual row with no price
 * @param marketBand    p25/median/p75 for the slice, guarded against relist churn; null when there is no price signal
 * @param priceDeltaPct asking price vs. the band median, rounded percent; null without a band
 * @param pricePercentile share of the slice's live asking prices at or below this car's price
 *                        (0-100); null when the slice has no live listings. Answers "how do I
 *                        rank against what a buyer is seeing right now", which the band median
 *                        alone does not
 * @param expectedDaysToSell   slice median days-to-sell; null when velocity confidence is RED
 * @param expectedDaysToSellP75 slow end of the same distribution
 * @param daysListed    days this listing has been live so far; null for manual rows with no publish date
 * @param aging         how this car's time on the market ranks against the slice's <em>live</em>
 *                      listings. Deliberately not measured against the two days-to-sell fields
 *                      above: those describe cars that sold, and an unsold car compared to them
 *                      is survivorship-biased — see {@code MarketAgingResolver}. Never null
 * @param marginAtAsking   asking price minus purchase price; null unless the dealer recorded a cost
 * @param marginAtMarket   band median minus purchase price — the margin the market actually supports
 * @param sliceFilter   the accepted rung's filter; null when no slice was resolvable
 */
@Builder
public record GarageBenchmarkView(
        Source source,
        Long itemId,
        ComparableScope scope,
        long soldCount,
        long activeCount,
        Confidence priceConfidence,
        Confidence velocityConfidence,
        Verdict verdict,
        BigDecimal askingPrice,
        MarketPriceBand marketBand,
        Integer priceDeltaPct,
        Integer pricePercentile,
        Integer expectedDaysToSell,
        Integer expectedDaysToSellP75,
        Integer daysListed,
        MarketAging aging,
        Integer purchasePrice,
        BigDecimal marginAtAsking,
        BigDecimal marginAtMarket,
        CarOfferFilterQuery sliceFilter
) {

    public enum Source {
        /** A row of {@code dealer_imported_offers} — a live mobile.bg listing of this dealer. */
        IMPORTED,
        /** A hand-entered {@code dealer_cars} row. */
        MANUAL
    }

    /**
     * The call on the asking price. Thresholds are policy, configured on
     * {@code GarageBenchmarkService}; the two "market" steps exist so a dealer can tell a normal
     * negotiating margin apart from a price the market will not answer at all.
     */
    public enum Verdict {
        /** Well under the band median — likely leaving money on the table. */
        UNDERPRICED,
        /** Under the band median, within the usual haggling range. */
        BELOW_MARKET,
        /** Effectively at the band median. */
        AT_MARKET,
        /** Over the band median, within the usual haggling range. */
        ABOVE_MARKET,
        /** Well over the band median — the main cause of a car that will not move. */
        OVERPRICED,
        /** No slice with a usable price signal, so no honest call can be made. */
        INSUFFICIENT_DATA
    }
}
