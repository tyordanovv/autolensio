import DashboardLayout from '@/components/layout/DashboardLayout';
import CarSearch from '@/components/dashboard/CarSearch';
import { BarChart3 } from 'lucide-react';
import { useTranslation } from 'react-i18next';

const Analytics = () => {
  const { t } = useTranslation();

  return (
    <DashboardLayout>
      <div className="max-w-7xl mx-auto">
        <div className="flex flex-col gap-4 animate-fade-in">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('analytics.title')}</h1>
            <p className="text-muted-foreground mt-1 text-sm sm:text-base">{t('analytics.subtitle')}</p>
          </div>
          <CarSearch />
        </div>

        <div className="mt-8 sm:mt-12 flex flex-col items-center justify-center card-glass p-8 sm:p-12">
          <div className="w-14 h-14 sm:w-16 sm:h-16 rounded-2xl bg-primary/10 border border-primary/20 flex items-center justify-center mb-6">
            <BarChart3 className="w-7 h-7 sm:w-8 sm:h-8 text-primary" />
          </div>
          <h2 className="text-lg sm:text-xl font-semibold text-foreground mb-2">{t('analytics.searchTitle')}</h2>
          <p className="text-muted-foreground text-center max-w-md text-sm sm:text-base">{t('analytics.searchDescription')}</p>
        </div>
      </div>
    </DashboardLayout>
  );
};

export default Analytics;