import { useMemo, useState } from 'react';
import { DashboardOverviewItem } from '@/types/dashboard';
import { Skeleton } from '@/components/ui/skeleton';
import { Input } from '@/components/ui/input';
import { DollarSign, Search } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useTranslation } from 'react-i18next';
import ConfidenceDot from './ConfidenceDot';

interface PriceDistributionProps {
  data: DashboardOverviewItem[];
  isLoading: boolean;
}

// Two full rows of the lg 2-column grid by default; expand three rows at a time.
const INITIAL_VISIBLE = 4;
const LOAD_MORE_STEP = 6;

const formatPrice = (price: number) => {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'EUR',
    maximumFractionDigits: 0,
  }).format(price);
};

const PriceDistribution = ({ data, isLoading }: PriceDistributionProps) => {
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
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-3 sm:gap-4">
          {[...Array(4)].map((_, i) => (
            <Skeleton key={i} className="h-32" />
          ))}
        </div>
      </div>
    );
  }

  const visibleData = filteredData.slice(0, visibleCount);
  const hasMore = visibleCount < filteredData.length;
  const maxPrice = Math.max(...data.map((d) => d.stats.priceP75), 1);

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-foreground">{t('priceDistribution.title')}</h2>
          <p className="text-xs sm:text-sm text-muted-foreground">{t('priceDistribution.subtitle')}</p>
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

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-3 sm:gap-4">
        {visibleData.map((item) => {
          const { stats } = item;
          const p25Width = (stats.priceP25 / maxPrice) * 100;
          const medianWidth = (stats.priceMedian / maxPrice) * 100;
          const p75Width = (stats.priceP75 / maxPrice) * 100;

          return (
            <div key={`${item.make}-${item.model}-${item.computedGeneration}`} className="card-glass p-4 sm:p-5">
              <div className="flex items-start justify-between mb-3 sm:mb-4">
                <div className="min-w-0">
                  <h3 className="font-semibold text-foreground truncate">{item.make} {item.model}</h3>
                  <p className="text-sm text-primary">{item.computedGeneration}</p>
                </div>
                <div className="flex items-center gap-2 flex-shrink-0">
                  <ConfidenceDot confidence={stats.priceConfidence} soldCount={stats.soldCount} />
                  <div className="p-2 rounded-lg bg-primary/10">
                    <DollarSign className="w-4 h-4 text-primary" />
                  </div>
                </div>
              </div>

              <div className="space-y-3">
                {/* Entry price */}
                <div className="space-y-1">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-muted-foreground">{t('priceDistribution.priceLow')}</span>
                    <span className="font-medium text-foreground">{formatPrice(stats.priceP25)}</span>
                  </div>
                  <div className="h-2 bg-secondary rounded-full overflow-hidden">
                    <div className="h-full bg-blue-500/60 rounded-full transition-all duration-500" style={{ width: `${p25Width}%` }} />
                  </div>
                </div>
                {/* Market price */}
                <div className="space-y-1">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-muted-foreground">{t('priceDistribution.priceMarket')}</span>
                    <span className="font-semibold text-primary">{formatPrice(stats.priceMedian)}</span>
                  </div>
                  <div className="h-3 bg-secondary rounded-full overflow-hidden">
                    <div className="h-full bg-gradient-to-r from-primary to-primary/60 rounded-full transition-all duration-500" style={{ width: `${medianWidth}%` }} />
                  </div>
                </div>
                {/* Premium price */}
                <div className="space-y-1">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-muted-foreground">{t('priceDistribution.priceHigh')}</span>
                    <span className="font-medium text-foreground">{formatPrice(stats.priceP75)}</span>
                  </div>
                  <div className="h-2 bg-secondary rounded-full overflow-hidden">
                    <div className="h-full bg-green-500/60 rounded-full transition-all duration-500" style={{ width: `${p75Width}%` }} />
                  </div>
                </div>
              </div>

              <div className="mt-4 pt-3 border-t border-border space-y-1.5">
                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>{t('priceDistribution.priceRange')}</span>
                  <span className="text-foreground font-medium">{formatPrice(stats.priceP75 - stats.priceP25)}</span>
                </div>
                {stats.askingGapPct != null && (
                  <p className="text-xs text-muted-foreground">
                    {t('stats.askingGap', { pct: stats.askingGapPct })}
                  </p>
                )}
              </div>
            </div>
          );
        })}
      </div>

      {hasMore && (
        <div className="flex justify-center">
          <Button variant="outline" onClick={() => setVisibleCount((c) => c + LOAD_MORE_STEP)}>
            {t('priceDistribution.showMore')} ({filteredData.length - visibleCount} {t('priceDistribution.remaining')})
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

export default PriceDistribution;
