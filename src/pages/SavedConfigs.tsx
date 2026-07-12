import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import DashboardLayout from '@/components/layout/DashboardLayout';
import { useAnalyticsConfigurations, useDeleteAnalyticsConfiguration } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { AnalyticsConfiguration, CarDetailFilters } from '@/services/dashboardApi';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog';
import { Bookmark, Eye, Trash2, SlidersHorizontal } from 'lucide-react';
import { toast } from 'sonner';

const configToFilters = (config: AnalyticsConfiguration): CarDetailFilters => ({
  minPs: config.minPs,
  maxPs: config.maxPs,
  minYear: config.minYear,
  maxYear: config.maxYear,
  minKm: config.minKm,
  maxKm: config.maxKm,
  fuel: config.fuel,
  gearbox: config.gearbox,
  allWheelDrive: config.allWheelDrive,
});

const FilterChip = ({ label }: { label: string }) => (
  <span className="inline-flex items-center px-2 py-0.5 rounded-full text-xs bg-primary/10 text-primary border border-primary/20 font-medium">
    {label}
  </span>
);

const buildFilterChips = (config: AnalyticsConfiguration, t: (key: string, opts?: Record<string, string>) => string): string[] => {
  const chips: string[] = [];
  if (config.fuel) chips.push(t(`fuel.${config.fuel}`, { defaultValue: config.fuel }));
  if (config.minYear != null || config.maxYear != null) {
    chips.push(`${config.minYear ?? '?'} – ${config.maxYear ?? '?'}`);
  }
  if (config.minKm != null || config.maxKm != null) {
    const min = config.minKm != null ? `${(config.minKm / 1000).toFixed(0)}k` : '0';
    const max = config.maxKm != null ? `${(config.maxKm / 1000).toFixed(0)}k` : '∞';
    chips.push(`${min} – ${max} km`);
  }
  if (config.minPs != null || config.maxPs != null) {
    chips.push(`${config.minPs ?? '?'} – ${config.maxPs ?? '?'} PS`);
  }
  if (config.gearbox) chips.push(t(`gearbox.${config.gearbox === 'semi-automatic' ? 'semiAutomatic' : config.gearbox}`, { defaultValue: config.gearbox }));
  if (config.allWheelDrive != null) chips.push(`${t('analyticsDetail.allWheelDriveFilter')}: ${config.allWheelDrive ? t('common.yes') : t('common.no')}`);
  return chips;
};

const ConfigCardSkeleton = () => (
  <Card>
    <CardHeader><Skeleton className="h-5 w-48" /></CardHeader>
    <CardContent className="space-y-3">
      <Skeleton className="h-4 w-64" />
      <Skeleton className="h-4 w-32" />
      <div className="flex gap-2 pt-2">
        <Skeleton className="h-9 w-32" />
        <Skeleton className="h-9 w-9" />
      </div>
    </CardContent>
  </Card>
);

const SavedConfigs = () => {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const { data: configs, isLoading, error } = useAnalyticsConfigurations();
  const deleteMutation = useDeleteAnalyticsConfiguration();
  const [deleteTarget, setDeleteTarget] = useState<string | null>(null);

  const handleRun = (config: AnalyticsConfiguration) => {
    navigate(
      `/analytics/${encodeURIComponent(config.make)}/${encodeURIComponent(config.model)}/${encodeURIComponent(config.generation)}`,
      { state: { filters: configToFilters(config) } }
    );
  };

  const handleDeleteConfirm = async () => {
    if (!deleteTarget) return;
    try {
      await deleteMutation.mutateAsync(deleteTarget);
      toast.success(t('savedConfigs.deletedSuccess'));
    } catch (err) {
      if (!isSessionExpiredError(err)) {
        toast.error(t('savedConfigs.failedToDelete'));
      }
    } finally {
      setDeleteTarget(null);
    }
  };

  if (error) {
    return (
      <DashboardLayout>
        <div className="flex items-center justify-center h-[50vh]">
          <p className="text-destructive text-lg">{t('savedConfigs.failedToLoad')}</p>
        </div>
      </DashboardLayout>
    );
  }

  return (
    <DashboardLayout>
      <div className="space-y-6 max-w-4xl mx-auto">
        <div className="flex flex-col gap-1 animate-fade-in">
          <h1 className="text-2xl font-bold tracking-tight">{t('savedConfigs.title')}</h1>
          <p className="text-muted-foreground">{t('savedConfigs.subtitle')}</p>
        </div>

        {isLoading ? (
          <div className="grid gap-4 md:grid-cols-2">
            {[0, 1, 2].map(i => <ConfigCardSkeleton key={i} />)}
          </div>
        ) : configs && configs.length === 0 ? (
          <div className="flex flex-col items-center justify-center py-20 text-center gap-4">
            <Bookmark className="h-12 w-12 text-muted-foreground/30" />
            <div>
              <p className="text-lg font-medium text-muted-foreground">{t('savedConfigs.noConfigs')}</p>
              <p className="text-sm text-muted-foreground/70 mt-1">{t('savedConfigs.noConfigsDesc')}</p>
            </div>
            <Button variant="outline" onClick={() => navigate('/analytics')}>
              {t('nav.advancedAnalytics')}
            </Button>
          </div>
        ) : (
          <div className="grid gap-4 md:grid-cols-2">
            {configs?.map(config => {
              const chips = buildFilterChips(config, t);
              return (
                <Card key={config.id} className="flex flex-col">
                  <CardHeader className="pb-2">
                    <CardTitle className="flex items-center gap-2 text-base">
                      <Bookmark className="h-4 w-4 text-primary flex-shrink-0" />
                      <span className="truncate">{config.configurationName}</span>
                    </CardTitle>
                    <p className="text-sm text-muted-foreground">
                      {config.make} {config.model} · {config.generation}
                    </p>
                  </CardHeader>
                  <CardContent className="flex flex-col gap-3 flex-1">
                    {chips.length > 0 ? (
                      <div className="flex items-center gap-1.5 flex-wrap">
                        <SlidersHorizontal className="h-3.5 w-3.5 text-muted-foreground flex-shrink-0" />
                        {chips.map(chip => <FilterChip key={chip} label={chip} />)}
                      </div>
                    ) : (
                      <p className="text-xs text-muted-foreground flex items-center gap-1.5">
                        <SlidersHorizontal className="h-3.5 w-3.5" />
                        {t('savedConfigs.noFilters')}
                      </p>
                    )}
                    <p className="text-xs text-muted-foreground mt-auto">
                      {new Date(config.createdAt).toLocaleDateString(
                        i18n.language === 'bg' ? 'bg-BG' : 'en-US',
                        { year: 'numeric', month: 'short', day: 'numeric' }
                      )}
                    </p>
                    <div className="flex gap-2 pt-1">
                      <Button size="sm" onClick={() => handleRun(config)} className="flex-1">
                        <Eye className="h-3.5 w-3.5 mr-1.5" />
                        {t('savedConfigs.runAnalytics')}
                      </Button>
                      <Button
                        size="sm"
                        variant="outline"
                        onClick={() => setDeleteTarget(config.id)}
                        className="text-destructive hover:bg-destructive/10 hover:text-destructive border-destructive/30"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </Button>
                    </div>
                  </CardContent>
                </Card>
              );
            })}
          </div>
        )}
      </div>

      <AlertDialog open={!!deleteTarget} onOpenChange={open => !open && setDeleteTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('savedConfigs.confirmDelete')}</AlertDialogTitle>
            <AlertDialogDescription>{t('savedConfigs.confirmDeleteDesc')}</AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>{t('savedConfigs.cancel')}</AlertDialogCancel>
            <AlertDialogAction
              onClick={handleDeleteConfirm}
              className="bg-destructive text-destructive-foreground hover:bg-destructive/90"
            >
              {t('savedConfigs.delete')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </DashboardLayout>
  );
};

export default SavedConfigs;
