import { useSoldPerformance, useActivity90d, usePriceDistribution } from '@/hooks/useDashboard';
import DashboardLayout from '@/components/layout/DashboardLayout';
import SoldPerformanceTable from '@/components/dashboard/SoldPerformanceTable';
import ActivityCards from '@/components/dashboard/ActivityCards';
import PriceDistribution from '@/components/dashboard/PriceDistribution';
import CarPicker from '@/components/dashboard/CarPicker';
import { useNavigate } from 'react-router-dom';
import { Skeleton } from '@/components/ui/skeleton';
import { Car, TrendingUp, Activity, DollarSign } from 'lucide-react';
import { useTranslation } from 'react-i18next';

const Dashboard = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { data: soldData, isLoading: soldLoading, error: soldError } = useSoldPerformance();
  const { data: activityData, isLoading: activityLoading, error: activityError } = useActivity90d();
  const { data: priceData, isLoading: priceLoading, error: priceError } = usePriceDistribution();

  const error = soldError || activityError || priceError;
  const isLoading = soldLoading || activityLoading || priceLoading;

  const avgDaysToSell = soldData?.length
    ? Math.round(soldData.reduce((sum, v) => sum + v.avgDaysToSell, 0) / soldData.length)
    : 0;
  const totalActive = activityData?.reduce((sum, v) => sum + v.active, 0) ?? 0;
  const avgSellThrough = activityData?.length
    ? activityData.reduce((sum, v) => {
        const total = v.active + v.soldLast90d;
        return sum + (total > 0 ? (v.soldLast90d / total) * 100 : 0);
      }, 0) / activityData.length
    : 0;
  const modelsTracked = activityData?.length ?? 0;

  const stats = [
    { label: t('dashboard.activeListings'), value: totalActive.toLocaleString(), icon: Activity, color: 'text-blue-500' },
    { label: t('dashboard.avgDaysToSell'), value: `${avgDaysToSell} ${t('dashboard.days')}`, icon: TrendingUp, color: 'text-green-500' },
    { label: t('dashboard.avgSellThrough'), value: `${avgSellThrough.toFixed(1)}%`, icon: DollarSign, color: 'text-yellow-500' },
    { label: t('dashboard.modelsTracked'), value: modelsTracked.toLocaleString(), icon: Car, color: 'text-primary' },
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
      <div className="space-y-6 sm:space-y-8 max-w-7xl mx-auto">
        <div className="flex flex-col gap-4 animate-fade-in">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('dashboard.title')}</h1>
            <p className="text-muted-foreground mt-1 text-sm sm:text-base">{t('dashboard.subtitle')}</p>
          </div>
          <CarPicker onSelect={(make, model, generation) => navigate(`/analytics/${encodeURIComponent(make)}/${encodeURIComponent(model)}/${encodeURIComponent(generation)}`)} />
        </div>

        <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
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
                    <p className="text-xs sm:text-sm text-muted-foreground truncate">{stat.label}</p>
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

        <SoldPerformanceTable data={soldData ?? []} isLoading={soldLoading} />
        <ActivityCards data={activityData ?? []} isLoading={activityLoading} />
        <PriceDistribution data={priceData ?? []} isLoading={priceLoading} />
      </div>
    </DashboardLayout>
  );
};

export default Dashboard;