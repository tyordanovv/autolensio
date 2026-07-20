import { useNavigate } from 'react-router-dom';
import DashboardLayout from '@/components/layout/DashboardLayout';
import CarPicker from '@/components/dashboard/CarPicker';
import { CarDetailFilters } from '@/services/dashboardApi';
import { AutoStartTour } from '@/contexts/OnboardingContext';
import { useTranslation } from 'react-i18next';
import { Info } from 'lucide-react';

const Analytics = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();

  const handleSelect = (make: string, model: string, generation: string, filters?: CarDetailFilters) => {
    navigate(
      `/analytics/${encodeURIComponent(make)}/${encodeURIComponent(model)}/${encodeURIComponent(generation)}`,
      { state: { filters } },
    );
  };

  return (
    <DashboardLayout>
      <AutoStartTour tourId="search" ready={true} />
      <div className="max-w-7xl mx-auto">
        <div className="flex flex-col gap-6 animate-fade-in">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('analytics.title')}</h1>
            <p className="text-muted-foreground mt-1 text-sm sm:text-base">{t('analytics.subtitle')}</p>
          </div>
          <div data-tour="search-picker" className="card-glass p-6 sm:p-8">
            <CarPicker onSelect={handleSelect} showFilters />
          </div>
          <div className="flex items-center gap-2 text-xs text-muted-foreground">
            <Info className="w-3.5 h-3.5 shrink-0" />
            <span>{t('analytics.dataNotice')}</span>
          </div>
        </div>
      </div>
    </DashboardLayout>
  );
};

export default Analytics;
