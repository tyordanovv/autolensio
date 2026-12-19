import { useMemo } from 'react';
import { Link } from 'react-router-dom';
import { ChevronRight } from 'lucide-react';
import { useDashboardOverview, useMarketDepth, useMarketSignals } from '@/hooks/useDashboard';
import { indexDepth } from '@/lib/marketSignals';
import DashboardLayout from '@/components/layout/DashboardLayout';
import MarketModels from '@/components/dashboard/MarketModels';
import MixTileCard from '@/components/market/MixTileCard';
import { Skeleton } from '@/components/ui/skeleton';
import { TooltipProvider } from '@/components/ui/tooltip';
import { AutoStartTour } from '@/contexts/OnboardingContext';
import { useTranslation } from 'react-i18next';

const Dashboard = () => {
  const { t } = useTranslation();
  const { data, isLoading, error } = useDashboardOverview();
  // Supply cover is a nice-to-have on each row: the list renders without it and fills in when it lands.
  const { data: depth } = useMarketDepth();
  const depthIndex = useMemo(() => indexDepth(depth?.models), [depth]);
  // The import mix (hybrids, EVs, diesel, cars over ten years) is the headline of the overview: where
  // the market is heading. It comes from the monthly signal run; without one the row is left out.
  const { data: signals, isLoading: signalsLoading } = useMarketSignals();
  const mix = signals?.trends.mix ?? [];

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
      <AutoStartTour tourId="dashboard" ready={!isLoading && !!data && !signalsLoading} />
      <div className="space-y-5 sm:space-y-6 max-w-7xl mx-auto">
        <div className="animate-fade-in">
          <h1 className="page-title">{t('dashboard.title')}</h1>
          <p className="text-muted-foreground mt-1 text-sm sm:text-base">{t('dashboard.subtitle')}</p>
        </div>

        {(signalsLoading || mix.length > 0) && (
          <TooltipProvider>
            <section data-tour="dashboard-stats" className="space-y-3 animate-fade-in">
              <div className="flex flex-col gap-1 sm:flex-row sm:items-baseline sm:justify-between sm:gap-4">
                <div>
                  <h2 className="text-base font-semibold text-foreground">{t('dashboard.trendsTitle')}</h2>
                  <p className="text-sm text-muted-foreground">{t('marketSignals.trendsSubtitle')}</p>
                </div>
                <Link
                  to="/market-signals"
                  className="inline-flex shrink-0 items-center gap-0.5 text-sm font-medium text-primary hover:underline"
                >
                  {t('dashboard.trendsLink')}
                  <ChevronRight className="w-4 h-4" aria-hidden />
                </Link>
              </div>
              <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
                {signalsLoading
                  ? [0, 1, 2, 3].map(i => (
                      <div key={i} className="card-glass p-4 space-y-3">
                        <Skeleton className="h-4 w-20" />
                        <Skeleton className="h-7 w-28" />
                        <Skeleton className="h-3 w-36" />
                      </div>
                    ))
                  : mix.map(tile => <MixTileCard key={tile.key} tile={tile} />)}
              </div>
            </section>
          </TooltipProvider>
        )}

        <div data-tour="dashboard-sold-table">
          <MarketModels data={data ?? []} isLoading={isLoading} depth={depthIndex} />
        </div>
      </div>
    </DashboardLayout>
  );
};

export default Dashboard;
