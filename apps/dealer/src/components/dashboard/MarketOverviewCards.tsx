import { Link } from 'react-router-dom';
import { DashboardOverviewItem } from '@/types/dashboard';
import { AlertTriangle, Clock, Database, HelpCircle } from 'lucide-react';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useTranslation } from 'react-i18next';
import BrandLogo from './BrandLogo';
import ConfidenceBars from './ConfidenceBars';
import { formatEur, formatMake, formatNumber } from '@/lib/format';
import { askingGapText } from '@/lib/marketCopy';
import { analyticsPath } from './marketSort';
import type { ModelSignal } from '@/types/market';
import SupplyCoverChip from '@/components/market/SupplyCoverChip';
import { depthKey } from '@/lib/marketSignals';

interface MarketOverviewCardsProps {
  items: DashboardOverviewItem[];
  /** Every band is drawn on the same 0..dearest-model scale so bars compare card to card. */
  priceScaleMax: number;
  depth?: Map<string, ModelSignal>;
}

const Hint = ({ text }: { text: string }) => (
  <Tooltip>
    <TooltipTrigger asChild>
      <button type="button" aria-label={text} onClick={e => e.preventDefault()} className="text-muted-foreground">
        <HelpCircle className="w-3.5 h-3.5 opacity-50 hover:opacity-100 cursor-help transition-opacity" />
      </button>
    </TooltipTrigger>
    <TooltipContent className="max-w-64 text-xs leading-relaxed">{text}</TooltipContent>
  </Tooltip>
);

/** The card view of "Market by model": one card per model, carrying everything that describes it. */
const MarketOverviewCards = ({ items, priceScaleMax, depth }: MarketOverviewCardsProps) => {
  const { t } = useTranslation();

  return (
    <TooltipProvider>
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-4">
        {items.map(item => {
          const { stats } = item;
          const totalActivity = stats.activeCount + stats.soldCount;
          const soldPercentage = totalActivity > 0 ? (stats.soldCount / totalActivity) * 100 : 0;
          const hasBand = stats.priceP25 != null && stats.priceMedian != null && stats.priceP75 != null;

          return (
            <Link
              key={`${item.make}-${item.model}-${item.computedGeneration}`}
              to={analyticsPath(item)}
              className="card-glass p-4 sm:p-5 hover:border-primary/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring transition-colors flex flex-col gap-3"
            >
              <div className="flex items-start justify-between gap-2">
                <div className="flex items-start gap-2 min-w-0">
                  <BrandLogo make={item.make} className="w-8 h-8 mt-0.5" />
                  <div className="min-w-0">
                    <h3 className="font-semibold text-foreground truncate">{formatMake(item.make)} {item.model}</h3>
                    <p className="text-sm text-primary truncate">{item.computedGeneration}</p>
                    <SupplyCoverChip depth={depth?.get(depthKey(item.make, item.model))} className="mt-1" />
                  </div>
                </div>
                {item.inventoryTrap && (
                  <Tooltip>
                    <TooltipTrigger asChild>
                      <span className="p-1.5 rounded-lg bg-yellow-500/10 cursor-help shrink-0">
                        <AlertTriangle className="w-4 h-4 text-yellow-500" />
                      </span>
                    </TooltipTrigger>
                    <TooltipContent className="max-w-64 text-xs leading-relaxed">
                      {t('activity.inventoryTrap')}
                    </TooltipContent>
                  </Tooltip>
                )}
              </div>

              {/* Median price leads; the p25–p75 band underneath shows where it sits on the shared
                  scale and how wide the spread is. The ends used to be unlabelled numbers. */}
              {hasBand ? (
                <div className="space-y-1.5">
                  <div className="flex items-center gap-1.5">
                    <ConfidenceBars confidence={stats.priceConfidence} />
                    <span className="text-xs text-muted-foreground">{t('stats.priceMarket')}</span>
                    <Hint text={t('marketOverview.priceBandHint')} />
                    <span className="ml-auto text-lg font-bold text-foreground tabular-nums">{formatEur(stats.priceMedian)}</span>
                  </div>
                  <div className="relative h-1.5 rounded-full bg-secondary overflow-hidden">
                    <span
                      className="absolute inset-y-0 rounded-full bg-gradient-to-r from-blue-500/60 to-green-500/60"
                      style={{
                        left: `${((stats.priceP25 as number) / priceScaleMax) * 100}%`,
                        width: `${(((stats.priceP75 as number) - (stats.priceP25 as number)) / priceScaleMax) * 100}%`,
                      }}
                      aria-hidden
                    />
                    <span
                      className="absolute inset-y-0 w-0.5 bg-foreground"
                      style={{ left: `${((stats.priceMedian as number) / priceScaleMax) * 100}%` }}
                      aria-hidden
                    />
                  </div>
                  <p className="text-xs text-muted-foreground tabular-nums">
                    {formatEur(stats.priceP25)} – {formatEur(stats.priceP75)}
                  </p>
                </div>
              ) : (
                <p className="text-xs text-muted-foreground">{t('stats.notEnoughPriceData')}</p>
              )}

              <div className="flex items-baseline justify-between gap-3 text-sm">
                <p className="text-xs text-muted-foreground flex items-center gap-1">
                  {t('activity.sellThroughRate')}
                  <Hint text={t('activity.sellThroughInfo')} />
                </p>
                <p className="font-semibold text-foreground tabular-nums">{soldPercentage.toFixed(1)}%</p>
              </div>
              {/* The bar belongs to the sell-through figure; it used to sit under "active listings". */}
              <div
                className="h-1.5 bg-secondary rounded-full overflow-hidden -mt-1"
                role="img"
                aria-label={`${t('activity.sellThroughRate')}: ${soldPercentage.toFixed(1)}%`}
                title={t('marketOverview.sellThroughHint')}
              >
                <div className="h-full bg-gradient-to-r from-primary to-primary/60" style={{ width: `${soldPercentage}%` }} />
              </div>

              <div className="mt-auto pt-3 border-t border-border space-y-1.5 text-xs text-muted-foreground">
                {/* Sample size, not a market metric — the sold/active split stays off the card. */}
                <p className="flex items-center gap-1.5">
                  <Database className="w-3.5 h-3.5 shrink-0" />
                  {t('marketOverview.basedOn', { offers: formatNumber(totalActivity) })}
                </p>
                {stats.dtsMedian != null && (
                  <p className="flex items-center gap-1.5">
                    <Clock className="w-3.5 h-3.5 shrink-0" />
                    {t('marketOverview.sellsIn', { days: stats.dtsMedian })}
                    <span className="ml-auto"><ConfidenceBars confidence={stats.dtsConfidence} /></span>
                  </p>
                )}
                {/* Sold speed and how much current stock is stuck are different populations.
                    Shown together because the gap between them is the point: a model that
                    "sells in 30 days" with 70% of its listings past three months has a
                    stagnant tail the sold figure alone cannot show. */}
                {stats.staleSharePct != null && (
                  <p className={`flex items-center gap-1.5 ${stats.staleSharePct >= 50 ? 'text-amber-600 dark:text-amber-400' : ''}`}>
                    {stats.staleSharePct >= 50
                      ? <AlertTriangle className="w-3.5 h-3.5 shrink-0" />
                      : <span className="w-3.5 shrink-0" aria-hidden />}
                    {t('marketOverview.staleShare', { pct: stats.staleSharePct, days: stats.staleAfterDays })}
                  </p>
                )}
                {stats.askingGapPct != null && (
                  <p className="flex items-center gap-1.5">
                    <span className="w-3.5 shrink-0" aria-hidden />
                    {askingGapText(t, stats.askingGapPct)}
                  </p>
                )}
              </div>
            </Link>
          );
        })}
      </div>
    </TooltipProvider>
  );
};

export default MarketOverviewCards;
