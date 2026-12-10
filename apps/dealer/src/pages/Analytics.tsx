import { Link, useNavigate } from 'react-router-dom';
import DashboardLayout from '@/components/layout/DashboardLayout';
import CarPicker from '@/components/dashboard/CarPicker';
import { CarDetailFilters } from '@/services/dashboardApi';
import { AutoStartTour } from '@/contexts/OnboardingContext';
import { useAnalyticsConfigurations } from '@/hooks/useDashboard';
import { useTranslation } from 'react-i18next';
import { ArrowRight, Bookmark, Info } from 'lucide-react';
import { configToFilters } from '@/lib/filterChips';
import { formatMake } from '@/lib/format';

const SAVED_PREVIEW = 4;

const Analytics = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { data: configs } = useAnalyticsConfigurations();

  const handleSelect = (make: string, model: string, generation: string, filters?: CarDetailFilters) => {
    navigate(
      `/analytics/${encodeURIComponent(make)}/${encodeURIComponent(model)}/${encodeURIComponent(generation)}`,
      { state: { filters } },
    );
  };

  const recent = (configs ?? []).slice(0, SAVED_PREVIEW);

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

          {/* The space under the form was empty; the slices a dealer already follows are the
              most likely next search, one click away. */}
          {recent.length > 0 && (
            <section className="space-y-3">
              <div className="flex items-center justify-between">
                <h2 className="text-base font-semibold text-foreground">{t('analytics.savedTitle')}</h2>
                <Link to="/saved-configs" className="text-sm text-primary hover:underline">
                  {t('analytics.viewAllSaved')}
                </Link>
              </div>
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                {recent.map(config => (
                  <button
                    key={config.id}
                    type="button"
                    onClick={() => handleSelect(config.make, config.model, config.generation, configToFilters(config))}
                    className="card-glass p-4 text-left hover:border-primary/40 transition-colors flex items-start gap-3 group"
                  >
                    <Bookmark className="h-4 w-4 text-primary mt-0.5 shrink-0" />
                    <span className="min-w-0 flex-1">
                      <span className="block font-medium text-foreground truncate">{config.configurationName}</span>
                      <span className="block text-xs text-muted-foreground truncate">
                        {formatMake(config.make)} {config.model} · {config.generation}
                      </span>
                    </span>
                    <ArrowRight className="h-4 w-4 text-muted-foreground group-hover:text-primary shrink-0 mt-0.5" />
                  </button>
                ))}
              </div>
            </section>
          )}
        </div>
      </div>
    </DashboardLayout>
  );
};

export default Analytics;
