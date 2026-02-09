import { useSoldPerformance, useActivity90d, usePriceDistribution } from '@/hooks/useDashboard';
import DashboardLayout from '@/components/layout/DashboardLayout';
import SoldPerformanceTable from '@/components/dashboard/SoldPerformanceTable';
import ActivityCards from '@/components/dashboard/ActivityCards';
import PriceDistribution from '@/components/dashboard/PriceDistribution';
import CarSearch from '@/components/dashboard/CarSearch';
import { Skeleton } from '@/components/ui/skeleton';
import { Car, TrendingUp, Activity, DollarSign } from 'lucide-react';

const Dashboard = () => {
  const { data: soldData, isLoading: soldLoading, error: soldError } = useSoldPerformance();
  const { data: activityData, isLoading: activityLoading, error: activityError } = useActivity90d();
  const { data: priceData, isLoading: priceLoading, error: priceError } = usePriceDistribution();

  const error = soldError || activityError || priceError;
  const isLoading = soldLoading || activityLoading || priceLoading;

  const totalSoldUnits = soldData?.reduce((sum, v) => sum + v.soldUnits, 0) ?? 0;
  const avgDaysToSell = soldData?.length
    ? Math.round(soldData.reduce((sum, v) => sum + v.avgDaysToSell, 0) / soldData.length)
    : 0;
  const totalActive = activityData?.reduce((sum, v) => sum + v.active, 0) ?? 0;
  const totalSold90d = activityData?.reduce((sum, v) => sum + v.soldLast90d, 0) ?? 0;

  const stats = [
    { label: 'Total Sold Units', value: totalSoldUnits.toLocaleString(), icon: Car, color: 'text-primary' },
    { label: 'Avg Days to Sell', value: `${avgDaysToSell} days`, icon: TrendingUp, color: 'text-green-500' },
    { label: 'Active Listings', value: totalActive.toLocaleString(), icon: Activity, color: 'text-blue-500' },
    { label: 'Sold (90 days)', value: totalSold90d.toLocaleString(), icon: DollarSign, color: 'text-yellow-500' },
  ];

  if (error) {
    return (
      <DashboardLayout>
        <div className="flex items-center justify-center h-[50vh]">
          <div className="text-center">
            <p className="text-destructive text-lg">Failed to load dashboard data</p>
            <p className="text-muted-foreground mt-2">{error.message}</p>
          </div>
        </div>
      </DashboardLayout>
    );
  }

  return (
    <DashboardLayout>
      <div className="space-y-8 max-w-7xl mx-auto">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 animate-fade-in">
          <div>
            <h1 className="text-3xl font-bold text-foreground">Dashboard Overview</h1>
            <p className="text-muted-foreground mt-1">
              Monitor your fleet performance and sales analytics
            </p>
          </div>
          <CarSearch />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {stats.map((stat, index) => (
            <div
              key={stat.label}
              className="card-glass p-6 animate-fade-in"
              style={{ animationDelay: `${index * 100}ms` }}
            >
              {isLoading ? (
                <div className="space-y-3">
                  <Skeleton className="h-4 w-24" />
                  <Skeleton className="h-8 w-32" />
                </div>
              ) : (
                <div className="flex items-start justify-between">
                  <div>
                    <p className="text-sm text-muted-foreground">{stat.label}</p>
                    <p className="text-2xl font-bold text-foreground mt-1">{stat.value}</p>
                  </div>
                  <div className="w-10 h-10 rounded-lg bg-primary/10 flex items-center justify-center">
                    <stat.icon className={`w-5 h-5 ${stat.color}`} />
                  </div>
                </div>
              )}
            </div>
          ))}
        </div>

        <SoldPerformanceTable
          data={soldData ?? []}
          isLoading={soldLoading}
        />

        <ActivityCards
          data={activityData ?? []}
          isLoading={activityLoading}
        />

        <PriceDistribution
          data={priceData ?? []}
          isLoading={priceLoading}
        />
      </div>
    </DashboardLayout>
  );
};

export default Dashboard;
