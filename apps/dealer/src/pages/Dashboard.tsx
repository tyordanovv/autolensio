import { useMemo } from 'react';
import { useDashboardOverview, useMarketDepth } from '@/hooks/useDashboard';
import { indexDepth } from '@/lib/marketSignals';
import DashboardLayout from '@/components/layout/DashboardLayout';
import MarketModels from '@/components/dashboard/MarketModels';
import { Skeleton } from '@/components/ui/skeleton';
import { HelpCircle } from 'lucide-react';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { AutoStartTour } from '@/contexts/OnboardingContext';
import { useTranslation } from 'react-i18next';
import { formatNumber } from '@/lib/format';

/** The value a given share of the list sits below (linear interpolation); the list must be sorted. */
const quantile = (sorted: number[], q: number) => {
  if (sorted.length === 0) return 0;
  const pos = (sorted.length - 1) * q;
  const lo = Math.floor(pos);
  const hi = Math.ceil(pos);
  return sorted[lo] + (sorted[hi] - sorted[lo]) * (pos - lo);
};

const ascending = (values: number[]) => [...values].sort((a, b) => a - b);

const Dashboard = () => {
  const { t } = useTranslation();
  const { data, isLoading, error } = useDashboardOverview();
  // Supply cover is a nice-to-have on each row: the list renders without it and fills in when it lands.
  const { data: depth } = useMarketDepth();
  const depthIndex = useMemo(() => indexDepth(depth?.models), [depth]);

  // An average on its own says nothing about whether one model is fast or slow, so each headline
  // figure carries the range the middle half of the models fall in, from the same overview data.
  const stats = useMemo(() => {
    const items = data ?? [];
    const days = ascending(items.map(v => v.stats.dtsMedian).filter((d): d is number => d != null));
    const sellThrough = ascending(items.map(v => {
      const total = v.stats.activeCount + v.stats.soldCount;
      return total > 0 ? (v.stats.soldCount / total) * 100 : 0;
    }));
    const mean = (values: number[]) => (values.length ? values.reduce((sum, v) => sum + v, 0) / values.length : 0);
    const offers = items.reduce((sum, v) => sum + v.stats.activeCount + v.stats.soldCount, 0);
    // Below four models a "middle half" is just the models themselves.
    const range = (values: number[]) =>
      values.length >= 4 ? { low: Math.round(quantile(values, 0.25)), high: Math.round(quantile(values, 0.75)) } : null;
    const daysRange = range(days);
    const sellThroughRange = range(sellThrough);

    return [
      {
        label: t('dashboard.avgDaysToSell'),
        value: `${Math.round(mean(days))} ${t('dashboard.days')}`,
        context: daysRange && t('dashboard.midRangeDays', daysRange),
        info: t('dashboard.avgDaysToSellInfo'),
      },
      {
        label: t('dashboard.avgSellThrough'),
        value: `${mean(sellThrough).toFixed(1)}%`,
        context: sellThroughRange && t('dashboard.midRangePct', sellThroughRange),
        info: t('dashboard.avgSellThroughInfo'),
      },
      {
        label: t('dashboard.modelsTracked'),
        value: formatNumber(items.length),
        context: offers > 0 ? t('dashboard.offersTracked', { offers: formatNumber(offers) }) : null,
        info: t('dashboard.modelsTrackedInfo'),
      },
    ];
  }, [data, t]);

  if (error) {
    return (
      <DashboardLayout>
        <div className="flex items-center justify-center h-[50vh]">
          <div className="text-center">
            <p className="text-destructive text-lg">{t('dashboard.failedToLoad')}</p>
            <p className="text-muted-foreground mt-2">{error.message}</p>
          </div>
        </div>
      </DashboardLayout>
    );
  }

  return (
    <DashboardLayout>
      <AutoStartTour tourId="dashboard" ready={!isLoading && !!data} />
      <div className="space-y-5 sm:space-y-6 max-w-7xl mx-auto">
        <div className="animate-fade-in">
          <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('dashboard.title')}</h1>
          <p className="text-muted-foreground mt-1 text-sm sm:text-base">{t('dashboard.subtitle')}</p>
        </div>

        <TooltipProvider>
          <div data-tour="dashboard-stats" className="grid grid-cols-1 sm:grid-cols-3 gap-3 sm:gap-4">
            {stats.map((stat, index) => (
              <div
                key={stat.label}
                className="card-glass px-4 py-4 sm:px-5 animate-fade-in"
                style={{ animationDelay: `${index * 100}ms` }}
              >
                {isLoading ? (
                  <div className="space-y-3">
                    <Skeleton className="h-4 w-24" />
                    <Skeleton className="h-8 w-28" />
                    <Skeleton className="h-4 w-40" />
                  </div>
                ) : (
                  <div className="min-w-0">
                    <div className="flex items-center gap-1">
                      <p className="text-sm text-muted-foreground truncate">{stat.label}</p>
                      <Tooltip>
                        <TooltipTrigger asChild>
                          <button
                            type="button"
                            aria-label={stat.label}
                            className="text-muted-foreground flex-shrink-0"
                          >
                            <HelpCircle className="w-3.5 h-3.5 opacity-50 hover:opacity-100 cursor-help transition-opacity" />
                          </button>
                        </TooltipTrigger>
                        <TooltipContent className="max-w-64 text-xs leading-relaxed">
                          {stat.info}
                        </TooltipContent>
                      </Tooltip>
                    </div>
                    <p className="text-2xl sm:text-3xl font-bold text-foreground tabular-nums mt-1">{stat.value}</p>
                    {stat.context && <p className="text-sm text-muted-foreground mt-1">{stat.context}</p>}
                  </div>
                )}
              </div>
            ))}
          </div>
        </TooltipProvider>

        <div data-tour="dashboard-sold-table">
          <MarketModels data={data ?? []} isLoading={isLoading} depth={depthIndex} />
        </div>
      </div>
    </DashboardLayout>
  );
};

export default Dashboard;
