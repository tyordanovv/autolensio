import { useDashboardOverview } from '@/hooks/useDashboard';
import DashboardLayout from '@/components/layout/DashboardLayout';
import SoldPerformanceTable from '@/components/dashboard/SoldPerformanceTable';
import ActivityCards from '@/components/dashboard/ActivityCards';
import PriceDistribution from '@/components/dashboard/PriceDistribution';
import CarPicker from '@/components/dashboard/CarPicker';
import { useNavigate } from 'react-router-dom';
import { Skeleton } from '@/components/ui/skeleton';
import { Car, TrendingUp, DollarSign, HelpCircle } from 'lucide-react';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { AutoStartTour } from '@/contexts/OnboardingContext';
import { useTranslation } from 'react-i18next';

const Dashboard = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { data, isLoading, error } = useDashboardOverview();

  const itemsWithVelocity = data?.filter(v => v.stats.dtsMedian != null) ?? [];
  const avgDaysToSell = itemsWithVelocity.length
    ? Math.round(itemsWithVelocity.reduce((sum, v) => sum + (v.stats.dtsMedian as number), 0) / itemsWithVelocity.length)
    : 0;
  const avgSellThrough = data?.length
    ? data.reduce((sum, v) => {
        const total = v.stats.activeCount + v.stats.soldCount;
        return sum + (total > 0 ? (v.stats.soldCount / total) * 100 : 0);
      }, 0) / data.length
    : 0;
  const modelsTracked = data?.length ?? 0;

  const stats = [
    { label: t('dashboard.avgDaysToSell'), value: `${avgDaysToSell} ${t('dashboard.days')}`, info: t('dashboard.avgDaysToSellInfo'), icon: TrendingUp, color: 'text-green-500' },
    { label: t('dashboard.avgSellThrough'), value: `${avgSellThrough.toFixed(1)}%`, info: t('dashboard.avgSellThroughInfo'), icon: DollarSign, color: 'text-yellow-500' },
    { label: t('dashboard.modelsTracked'), value: modelsTracked.toLocaleString(), info: t('dashboard.modelsTrackedInfo'), icon: Car, color: 'text-primary' },
  ];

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
      <div className="space-y-6 sm:space-y-8 max-w-7xl mx-auto">
        <div className="flex flex-col gap-4 animate-fade-in">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('dashboard.title')}</h1>
            <p className="text-muted-foreground mt-1 text-sm sm:text-base">{t('dashboard.subtitle')}</p>
          </div>
          <div data-tour="dashboard-search">
            <CarPicker onSelect={(make, model, generation) => navigate(`/analytics/${encodeURIComponent(make)}/${encodeURIComponent(model)}/${encodeURIComponent(generation)}`)} />
          </div>
        </div>

        <TooltipProvider>
          <div data-tour="dashboard-stats" className="grid grid-cols-1 sm:grid-cols-3 gap-3 sm:gap-4">
            {stats.map((stat, index) => (
              <div
                key={stat.label}
                className="card-glass p-4 sm:p-6 animate-fade-in"
                style={{ animationDelay: `${index * 100}ms` }}
              >
                {isLoading ? (
                  <div className="space-y-3">
                    <Skeleton className="h-4 w-20 sm:w-24" />
                    <Skeleton className="h-6 sm:h-8 w-24 sm:w-32" />
                  </div>
                ) : (
                  <div className="flex items-start justify-between">
                    <div className="min-w-0">
                      <div className="flex items-center gap-1">
                        <p className="text-xs sm:text-sm text-muted-foreground truncate">{stat.label}</p>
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
                      <p className="text-lg sm:text-2xl font-bold text-foreground mt-1">{stat.value}</p>
                    </div>
                    <div className="w-8 h-8 sm:w-10 sm:h-10 rounded-lg bg-primary/10 flex items-center justify-center flex-shrink-0">
                      <stat.icon className={`w-4 h-4 sm:w-5 sm:h-5 ${stat.color}`} />
                    </div>
                  </div>
                )}
              </div>
            ))}
          </div>
        </TooltipProvider>

        <div data-tour="dashboard-sold-table">
          <SoldPerformanceTable data={data ?? []} isLoading={isLoading} />
        </div>
        <ActivityCards data={data ?? []} isLoading={isLoading} />
        <PriceDistribution data={data ?? []} isLoading={isLoading} />
      </div>
    </DashboardLayout>
  );
};

export default Dashboard;