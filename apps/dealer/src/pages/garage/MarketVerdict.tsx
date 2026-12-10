import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';
import { ArrowRight, TrendingUp, Clock, AlertTriangle } from 'lucide-react';
import {
  GarageAgingVerdict,
  GarageBenchmarkResponse,
  GarageVerdict,
  analyticsLinkToPath,
} from '@/services/dashboardApi';
import {
  Tooltip as UITooltip,
  TooltipContent,
  TooltipProvider,
  TooltipTrigger,
} from '@/components/ui/tooltip';
import { Button } from '@/components/ui/button';
import { formatEur } from '@/lib/format';

/**
 * Colour is the whole point of the pill: a dealer scans a grid of cards and should be able to
 * spot the problem ones without reading. Under- and over-market share the amber "worth a look"
 * treatment because both cost money — one in margin, the other in days.
 */
const VERDICT_STYLE: Record<GarageVerdict, string> = {
  UNDERPRICED:       'bg-amber-500/15 text-amber-600 dark:text-amber-400 border-amber-500/30',
  BELOW_MARKET:      'bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 border-emerald-500/30',
  AT_MARKET:         'bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 border-emerald-500/30',
  ABOVE_MARKET:      'bg-amber-500/15 text-amber-600 dark:text-amber-400 border-amber-500/30',
  OVERPRICED:        'bg-destructive/15 text-destructive border-destructive/30',
  INSUFFICIENT_DATA: 'bg-muted text-muted-foreground border-border',
};

/**
 * Only the two bad outcomes get a pill. FRESH and NORMAL are the common case and would just
 * add a second badge to every card, drowning out the one that means something; they still
 * show up as a neutral line in the details below.
 */
const AGING_PILL_STYLE: Partial<Record<GarageAgingVerdict, string>> = {
  SLOW:  'bg-amber-500/15 text-amber-600 dark:text-amber-400 border-amber-500/30',
  STUCK: 'bg-destructive/15 text-destructive border-destructive/30',
};

const money = (value: number | null | undefined) => formatEur(value);

// Past this distance from the market midpoint the likeliest story is a data-entry slip
// (an extra zero, a BGN amount), not a pricing decision. The card then says only that: scoring
// a typo as "+1100% over the market", with a percentile and an expected sale time under it,
// buried the one thing the dealer had to do under a wall of red.
const TYPO_DELTA_PCT = 100;

const signed = (value: number) => (value >= 0 ? `+${value}` : `${value}`);

/**
 * Position of the asking price inside the band, as a percentage of the track width.
 * Clamped so a wildly off price still renders at an edge instead of overflowing the card.
 */
const markerPosition = (price: number, low: number, high: number): number => {
  if (high <= low) return 50;
  return Math.min(100, Math.max(0, ((price - low) / (high - low)) * 100));
};

interface Props {
  benchmark: GarageBenchmarkResponse | undefined;
  loading: boolean;
  /** The price comes from the dealer's mobile.bg listing, so it can only be corrected there. */
  imported?: boolean;
  /** Opens the car's edit form; only for cars whose price the dealer typed in here. */
  onFixPrice?: () => void;
}

const MarketVerdict = ({ benchmark, loading, imported = false, onFixPrice }: Props) => {
  const { t } = useTranslation();

  if (loading) {
    return <div className="h-16 rounded-lg bg-muted/40 animate-pulse" aria-hidden />;
  }
  if (!benchmark) return null;

  const {
    verdict, priceDeltaPct, pricePercentile, askingPrice,
    marketLow, marketMid, marketHigh, bandSource, scope,
    expectedDaysToSell, daysListed, aging, agingVerdict, agePercentile,
    medianDaysListed, slowDaysListed, stuckDaysListed,
    marginAtMarket, analyticsLink,
  } = benchmark;

  const hasBand = marketLow != null && marketMid != null && marketHigh != null;
  const hasAgeRank = agingVerdict !== 'UNKNOWN' && daysListed != null && agePercentile != null;

  // A price outside the band used to be a dot pinned to the bar's end, whether it was 1% or
  // 1000% past it. Say how far out it is.
  const outOfRange = hasBand && askingPrice != null
    ? askingPrice > marketHigh
      ? t('verdictDetail.aboveRange', { pct: Math.round(((askingPrice - marketHigh) / marketHigh) * 100) })
      : askingPrice < marketLow
        ? t('verdictDetail.belowRange', { pct: Math.round(((marketLow - askingPrice) / marketLow) * 100) })
        : null
    : null;
  const likelyTypo = priceDeltaPct != null && Math.abs(priceDeltaPct) >= TYPO_DELTA_PCT;

  return (
    <div className="rounded-lg border border-border/60 bg-muted/20 p-3 space-y-2.5">

      <div className="flex items-center justify-between gap-2">
        <span className="flex items-center gap-1.5 flex-wrap">
          {likelyTypo ? (
            <span className="inline-flex items-center gap-1 whitespace-nowrap px-2 py-0.5 rounded-full text-xs font-semibold border bg-amber-500/15 text-amber-700 dark:text-amber-400 border-amber-500/30">
              <AlertTriangle className="h-3 w-3" aria-hidden />
              {t('verdictDetail.priceTypoTitle')}
            </span>
          ) : (
            <span className={`inline-flex items-center whitespace-nowrap px-2 py-0.5 rounded-full text-xs font-semibold border ${VERDICT_STYLE[verdict]}`}>
              {t(`verdict.${verdict}`)}
              {priceDeltaPct != null && verdict !== 'AT_MARKET' && (
                <span className="ml-1 tabular-nums">{signed(priceDeltaPct)}%</span>
              )}
            </span>
          )}
          {AGING_PILL_STYLE[agingVerdict] && (
            <span className={`inline-flex items-center gap-1 whitespace-nowrap px-2 py-0.5 rounded-full text-xs font-semibold border ${AGING_PILL_STYLE[agingVerdict]}`}>
              <Clock className="h-2.5 w-2.5" aria-hidden />
              {t(`agingVerdict.${agingVerdict}`)}
            </span>
          )}
        </span>
        {scope && scope !== 'SPEC' && (
          <TooltipProvider>
            <UITooltip>
              <TooltipTrigger asChild>
                <span className="min-w-0 text-right text-[11px] uppercase tracking-wide text-muted-foreground cursor-help">
                  {t(`verdictScope.${scope}Short`)}
                </span>
              </TooltipTrigger>
              <TooltipContent className="max-w-64 text-xs leading-relaxed">
                {t(`verdictScope.${scope}`)}
              </TooltipContent>
            </UITooltip>
          </TooltipProvider>
        )}
      </div>

      {likelyTypo && (
        <div className="space-y-2">
          <p className="text-xs leading-relaxed text-muted-foreground">
            {hasBand && askingPrice != null
              ? <>{t('verdictDetail.priceTypoRange', { price: money(askingPrice), low: money(marketLow), high: money(marketHigh) })} {t('verdictDetail.priceTypoHint')}</>
              : t('verdictDetail.priceTypo')}
            {imported && <> {t('verdictDetail.priceTypoImported')}</>}
          </p>
          {onFixPrice && (
            <Button type="button" size="sm" variant="outline" className="h-8" onClick={onFixPrice}>
              {t('verdictDetail.fixPrice')}
            </Button>
          )}
        </div>
      )}

      {!likelyTypo && hasBand && askingPrice != null && (
        <div className="space-y-1">
          {/* The band as a track with the dealer's own price on it — the fastest read of
              "where am I" there is, and it also shows how wide the market's spread is. */}
          <div className="relative h-1.5 rounded-full bg-gradient-to-r from-emerald-500/40 via-muted-foreground/30 to-destructive/40">
            <span
              className="absolute top-1/2 -translate-y-1/2 -translate-x-1/2 w-3 h-3 rounded-full border-2 border-background bg-foreground shadow"
              style={{ left: `${markerPosition(askingPrice, marketLow, marketHigh)}%` }}
              aria-hidden
            />
          </div>
          <div className="flex justify-between text-xs text-muted-foreground tabular-nums">
            <span>{money(marketLow)}</span>
            <span className="font-medium text-foreground">{money(marketMid)}</span>
            <span>{money(marketHigh)}</span>
          </div>
          {outOfRange && (
            <p className="text-xs text-muted-foreground">
              {t('verdictDetail.yourPrice', { price: money(askingPrice) })} · {outOfRange}
            </p>
          )}
        </div>
      )}

      {!likelyTypo && (
      <div className="space-y-1 text-xs text-muted-foreground">
        {pricePercentile != null && (
          <p className="flex items-center gap-1.5">
            <TrendingUp className="h-3 w-3 shrink-0" />
            {t('verdictDetail.percentile', { pct: pricePercentile })}
          </p>
        )}
        {/* Two different measurements, deliberately on two lines. How fast comparable cars
            sold cannot say whether THIS unsold car has sat too long — only the ages of the
            listings it is competing against can, so that gets its own line and its own rank. */}
        {expectedDaysToSell != null && (
          <p className="flex items-center gap-1.5">
            <Clock className="h-3 w-3 shrink-0" />
            {t('verdictDetail.daysExpected', { expected: expectedDaysToSell })}
          </p>
        )}
        {hasAgeRank && (
          <TooltipProvider>
            <UITooltip>
              <TooltipTrigger asChild>
                <p className={`flex items-center gap-1.5 cursor-help ${aging ? 'text-amber-600 dark:text-amber-400' : ''}`}>
                  {aging ? <AlertTriangle className="h-3 w-3 shrink-0" /> : <span className="w-3 shrink-0" aria-hidden />}
                  {t('verdictDetail.ageRank', { days: daysListed, pct: agePercentile })}
                </p>
              </TooltipTrigger>
              <TooltipContent className="max-w-72 text-xs leading-relaxed">
                {medianDaysListed != null && slowDaysListed != null && stuckDaysListed != null
                  ? t('verdictDetail.ageRankHint', {
                      median: medianDaysListed,
                      slow: slowDaysListed,
                      stuck: stuckDaysListed,
                    })
                  : t('verdictDetail.ageRankBasis')}
              </TooltipContent>
            </UITooltip>
          </TooltipProvider>
        )}
        {marginAtMarket != null && (
          <p className="flex items-center gap-1.5">
            <span className="w-3 shrink-0" aria-hidden />
            {t('verdictDetail.marginAtMarket')}:{' '}
            <span className={marginAtMarket >= 0 ? 'text-emerald-600 dark:text-emerald-400' : 'text-destructive'}>
              {marginAtMarket >= 0 ? '+' : ''}{money(marginAtMarket)}
            </span>
          </p>
        )}
        {verdict === 'INSUFFICIENT_DATA' && (
          <p>{t('verdictDetail.insufficient')}</p>
        )}
        {/* The band leaning on live listings rather than recorded sales is a real caveat,
            not a footnote — say it wherever the numbers are shown. */}
        {bandSource === 'LISTING_ANCHORED' && (
          <p className="italic">{t('verdictDetail.listingAnchored')}</p>
        )}
      </div>
      )}

      {analyticsLink && (
        <Link
          to={analyticsLinkToPath(analyticsLink)}
          className="inline-flex items-center gap-1 text-xs font-medium text-primary hover:underline"
        >
          {t('verdictDetail.openAnalytics')}
          <ArrowRight className="h-3 w-3" />
        </Link>
      )}
    </div>
  );
};

export default MarketVerdict;
