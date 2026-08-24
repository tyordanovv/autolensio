import { useMemo, useState } from 'react';
import { DashboardOverviewItem } from '@/types/dashboard';
import { Skeleton } from '@/components/ui/skeleton';
import { Input } from '@/components/ui/input';
import { AlertTriangle, Clock, HelpCircle, Search } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useTranslation } from 'react-i18next';
import BrandLogo from './BrandLogo';
import ConfidenceDot from './ConfidenceDot';

interface MarketOverviewCardsProps {
  data: DashboardOverviewItem[];
  isLoading: boolean;
}

// One full row of the lg 3-column grid by default; expand two rows at a time.
const INITIAL_VISIBLE = 6;
const LOAD_MORE_STEP = 6;

const formatPrice = (price: number | null) =>
  price == null
    ? '—'
    : new Intl.NumberFormat('en-US', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 }).format(price);

/**
 * Activity and pricing used to be two sections over the same list, each with its own search
 * box and its own "show more" — so answering "is this model worth stocking?" meant finding
 * the same card twice, in two different sort positions. One card per model instead, carrying
 * everything that describes it.
 */
const MarketOverviewCards = ({ data, isLoading }: MarketOverviewCardsProps) => {
  const { t } = useTranslation();
  const [search, setSearch] = useState('');
  const [visibleCount, setVisibleCount] = useState(INITIAL_VISIBLE);

  const filteredData = useMemo(() => {
    const q = search.toLowerCase();
    return data.filter(
      (item) =>
        item.make.toLowerCase().includes(q) ||
        item.model.toLowerCase().includes(q) ||
        item.computedGeneration.toLowerCase().includes(q)
    );
  }, [data, search]);

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-8 w-48" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-4">
          {[...Array(6)].map((_, i) => (
            <Skeleton key={i} className="h-56" />
          ))}
        </div>
      </div>
    );
  }

  const visibleData = filteredData.slice(0, visibleCount);
  const hasMore = visibleCount < filteredData.length;
  // Every band is drawn on the same 0..dearest-tracked-model scale, so the bars stay
  // comparable card to card — a cheap model reads as a short bar near the left. Nulls are
  // filtered out first: one missing p75 used to turn this into NaN and collapse every bar.
  const priceScaleMax = Math.max(
    ...data.map((d) => d.stats.priceP75).filter((p): p is number => p != null),
    1
  );

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-foreground">{t('marketOverview.title')}</h2>
          <p className="text-xs sm:text-sm text-muted-foreground">{t('marketOverview.subtitle')}</p>
        </div>
        <div className="relative w-full sm:w-64">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
          <Input
            placeholder={t('soldPerformance.searchPlaceholder')}
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setVisibleCount(INITIAL_VISIBLE);
            }}
            className="pl-10 input-automotive"
          />
        </div>
      </div>

      <TooltipProvider>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-4">
          {visibleData.map((item) => {
            const { stats } = item;
            const totalActivity = stats.activeCount + stats.soldCount;
            const soldPercentage = totalActivity > 0 ? (stats.soldCount / totalActivity) * 100 : 0;
            const hasBand = stats.priceP25 != null && stats.priceMedian != null && stats.priceP75 != null;

            return (
              <div
                key={`${item.make}-${item.model}-${item.computedGeneration}`}
                className="card-glass p-4 sm:p-5 hover:border-primary/30 transition-colors flex flex-col gap-3"
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="flex items-start gap-2 min-w-0">
                    <BrandLogo make={item.make} className="w-8 h-8 mt-0.5" />
                    <div className="min-w-0">
                      <h3 className="font-semibold text-foreground truncate">{item.make}</h3>
                      <p className="text-sm text-muted-foreground truncate">
                        {item.model} <span className="text-primary">({item.computedGeneration})</span>
                      </p>
                    </div>
                  </div>
                  <div className="flex items-center gap-2 flex-shrink-0">
                    {item.inventoryTrap && (
                      <Tooltip>
                        <TooltipTrigger asChild>
                          <span className="p-1.5 rounded-lg bg-yellow-500/10 cursor-help">
                            <AlertTriangle className="w-4 h-4 text-yellow-500" />
                          </span>
                        </TooltipTrigger>
                        <TooltipContent className="max-w-64 text-xs leading-relaxed">
                          {t('activity.inventoryTrap')}
                        </TooltipContent>
                      </Tooltip>
                    )}
                    <ConfidenceDot confidence={stats.priceConfidence} soldCount={stats.soldCount} />
                  </div>
                </div>

                {/* One track instead of the three separate bars this replaced: the p25–p75 band
                    is drawn as a segment on the shared price scale with the median marked, so a
                    glance gives both where the model sits and how wide its spread is. */}
                {hasBand && (
                  <div className="space-y-1">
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
                    <div className="flex justify-between text-[10px] text-muted-foreground tabular-nums">
                      <span>{formatPrice(stats.priceP25)}</span>
                      <span className="font-semibold text-foreground text-xs">{formatPrice(stats.priceMedian)}</span>
                      <span>{formatPrice(stats.priceP75)}</span>
                    </div>
                  </div>
                )}

                <div className="space-y-2">
                  <div className="flex items-center justify-between">
                    <div className="flex items-center gap-2">
                      <span className="w-2 h-2 rounded-full bg-blue-500" />
                      <span className="text-xs sm:text-sm text-muted-foreground">{t('activity.active')}</span>
                    </div>
                    <span className="font-semibold text-foreground">{stats.activeCount}</span>
                  </div>

                  <div className="h-2 bg-secondary rounded-full overflow-hidden">
                    <div
                      className="h-full bg-gradient-to-r from-primary to-primary/60 transition-all duration-500"
                      style={{ width: `${soldPercentage}%` }}
                    />
                  </div>

                  <div className="flex items-center justify-between text-xs">
                    <div className="flex items-center gap-1 text-muted-foreground">
                      <span>{t('activity.sellThroughRate')}</span>
                      <Tooltip>
                        <TooltipTrigger asChild>
                          <HelpCircle className="w-3.5 h-3.5 opacity-50 hover:opacity-100 cursor-help transition-opacity" />
                        </TooltipTrigger>
                        <TooltipContent className="max-w-64 text-xs leading-relaxed">
                          {t('activity.sellThroughInfo')}
                        </TooltipContent>
                      </Tooltip>
                    </div>
                    <span className="text-primary font-medium">{soldPercentage.toFixed(1)}%</span>
                  </div>
                </div>

                <div className="mt-auto pt-3 border-t border-border space-y-1.5 text-xs text-muted-foreground">
                  {stats.dtsMedian != null && (
                    <p className="flex items-center gap-1.5">
                      <Clock className="w-3.5 h-3.5 shrink-0" />
                      {t('marketOverview.sellsIn', { days: stats.dtsMedian })}
                    </p>
                  )}
                  {/* Sold speed and how long current stock has waited are different populations.
                      Shown together because the gap between them is the point: a model that
                      "sells in 30 days" whose live listings average 120 has a stagnant tail. */}
                  {stats.liveDaysListedMedian != null && (
                    <Tooltip>
                      <TooltipTrigger asChild>
                        <p className="flex items-center gap-1.5 cursor-help">
                          <span className="w-3.5 shrink-0" aria-hidden />
                          {t('marketOverview.liveAge', { days: stats.liveDaysListedMedian })}
                        </p>
                      </TooltipTrigger>
                      <TooltipContent className="max-w-72 text-xs leading-relaxed">
                        {stats.liveDaysListedP75 != null
                          ? t('marketOverview.liveAgeHint', {
                              median: stats.liveDaysListedMedian,
                              p75: stats.liveDaysListedP75,
                            })
                          : t('marketOverview.liveAgeBasis')}
                      </TooltipContent>
                    </Tooltip>
                  )}
                  {stats.askingGapPct != null && (
                    <p>{t('stats.askingGap', { pct: stats.askingGapPct })}</p>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      </TooltipProvider>

      {hasMore && (
        <div className="flex justify-center">
          <Button variant="outline" onClick={() => setVisibleCount((c) => c + LOAD_MORE_STEP)}>
            {t('marketOverview.showMore')} ({filteredData.length - visibleCount} {t('marketOverview.remaining')})
          </Button>
        </div>
      )}

      {filteredData.length === 0 && (
        <div className="text-center py-8 text-muted-foreground">
          {t('soldPerformance.noResults')} "{search}"
        </div>
      )}
    </div>
  );
};

export default MarketOverviewCards;
