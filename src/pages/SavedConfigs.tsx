import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import DashboardLayout from '@/components/layout/DashboardLayout';
import {
  useAnalyticsConfigurations,
  useDeleteAnalyticsConfiguration,
  useGenerationStats,
  useUpdateAnalyticsConfiguration,
} from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { AnalyticsConfiguration } from '@/services/dashboardApi';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Skeleton } from '@/components/ui/skeleton';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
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
import { ArrowRight, Bookmark, Pencil, Trash2, SlidersHorizontal } from 'lucide-react';
import { toast } from 'sonner';
import ConfidenceDot from '@/components/dashboard/ConfidenceDot';
import { buildFilterChips, configToFilters } from '@/lib/filterChips';
import { formatEur, formatMake } from '@/lib/format';

const configToRequest = (config: AnalyticsConfiguration, name: string) => ({
  configurationName: name,
  make: config.make,
  model: config.model,
  generation: config.generation,
  ...configToFilters(config),
});

const ConfigCardSkeleton = () => (
  <Card>
    <CardHeader><Skeleton className="h-5 w-48" /></CardHeader>
    <CardContent className="space-y-3">
      <Skeleton className="h-4 w-64" />
      <Skeleton className="h-12 w-full" />
      <div className="flex gap-2 pt-2">
        <Skeleton className="h-9 w-32" />
        <Skeleton className="h-9 w-9" />
      </div>
    </CardContent>
  </Card>
);

/**
 * The reason to save a slice is to come back and see where it stands now. The card used to show
 * only its name and filters, so every check meant opening the full analysis.
 *
 * The figures are the whole generation's, from the overview — not the saved slice's. Fetching the
 * filtered analysis per card would record one billable analytics query per saved card on every
 * visit to this page; the exact slice is one click away on "Open analytics".
 */
const ConfigMarketNow = ({ config, hasFilters }: { config: AnalyticsConfiguration; hasFilters: boolean }) => {
  const { t } = useTranslation();
  const generationStats = useGenerationStats();
  const item = generationStats(config.make, config.model, config.generation);

  if (!item) return null;
  const { stats } = item;

  return (
    <div className="rounded-lg border border-border/60 bg-muted/20 p-3 space-y-1.5">
    <div className="grid grid-cols-2 gap-3">
      <div>
        <p className="text-xs text-muted-foreground">{t('savedConfigs.marketNow')}</p>
        <p className="flex items-center gap-1.5 font-semibold text-foreground tabular-nums">
          {stats.priceMedian != null ? formatEur(stats.priceMedian) : '—'}
          <ConfidenceDot confidence={stats.priceConfidence} />
        </p>
      </div>
      <div>
        <p className="text-xs text-muted-foreground">{t('savedConfigs.dtsNow')}</p>
        <p className="flex items-center gap-1.5 font-semibold text-foreground tabular-nums">
          {stats.dtsMedian != null ? `~${stats.dtsMedian} ${t('dashboard.days')}` : '—'}
          <ConfidenceDot confidence={stats.dtsConfidence} />
        </p>
      </div>
    </div>
    {hasFilters && <p className="text-[11px] text-muted-foreground">{t('savedConfigs.generationWide')}</p>}
    </div>
  );
};

const SavedConfigs = () => {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const { data: configs, isLoading, error } = useAnalyticsConfigurations();
  const deleteMutation = useDeleteAnalyticsConfiguration();
  const updateMutation = useUpdateAnalyticsConfiguration();
  const [deleteTarget, setDeleteTarget] = useState<string | null>(null);
  const [renameTarget, setRenameTarget] = useState<AnalyticsConfiguration | null>(null);
  const [newName, setNewName] = useState('');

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

  const openRename = (config: AnalyticsConfiguration) => {
    setRenameTarget(config);
    setNewName(config.configurationName);
  };

  const handleRename = async () => {
    if (!renameTarget || !newName.trim()) return;
    try {
      await updateMutation.mutateAsync({ id: renameTarget.id, data: configToRequest(renameTarget, newName.trim()) });
      toast.success(t('savedConfigs.renamedSuccess'));
      setRenameTarget(null);
    } catch (err) {
      if (!isSessionExpiredError(err)) {
        toast.error(t('savedConfigs.failedToRename'));
      }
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
      <div className="space-y-6 max-w-7xl mx-auto">
        <div className="flex flex-col gap-1 animate-fade-in">
          <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('savedConfigs.title')}</h1>
          <p className="text-muted-foreground text-sm sm:text-base">{t('savedConfigs.subtitle')}</p>
        </div>

        {isLoading ? (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {[0, 1, 2].map(i => <ConfigCardSkeleton key={i} />)}
          </div>
        ) : configs && configs.length === 0 ? (
          <div className="card-glass flex flex-col items-center justify-center py-20 text-center gap-4">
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
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {configs?.map(config => {
              const chips = buildFilterChips(configToFilters(config), t);
              return (
                <Card key={config.id} className="flex flex-col">
                  <CardHeader className="pb-2">
                    <CardTitle className="flex items-center gap-2 text-base">
                      <Bookmark className="h-4 w-4 text-primary flex-shrink-0" />
                      <span className="truncate">{config.configurationName}</span>
                      <button
                        type="button"
                        onClick={() => openRename(config)}
                        aria-label={t('savedConfigs.rename')}
                        title={t('savedConfigs.rename')}
                        className="ml-auto text-muted-foreground hover:text-foreground p-1 rounded"
                      >
                        <Pencil className="h-3.5 w-3.5" />
                      </button>
                    </CardTitle>
                    <p className="text-sm text-muted-foreground">
                      {formatMake(config.make)} {config.model} · {config.generation}
                    </p>
                  </CardHeader>
                  <CardContent className="flex flex-col gap-3 flex-1">
                    {chips.length > 0 ? (
                      <div className="flex items-center gap-1.5 flex-wrap">
                        <SlidersHorizontal className="h-3.5 w-3.5 text-muted-foreground flex-shrink-0" />
                        {chips.map(chip => (
                          <span
                            key={chip.key}
                            className="inline-flex items-center px-2 py-0.5 rounded-full text-xs bg-primary/10 text-primary border border-primary/20 font-medium"
                          >
                            {chip.label}
                          </span>
                        ))}
                      </div>
                    ) : (
                      <p className="text-xs text-muted-foreground flex items-center gap-1.5">
                        <SlidersHorizontal className="h-3.5 w-3.5" />
                        {t('savedConfigs.noFilters')}
                      </p>
                    )}
                    <ConfigMarketNow config={config} hasFilters={chips.length > 0} />
                    <p className="text-xs text-muted-foreground mt-auto">
                      {new Date(config.createdAt).toLocaleDateString(
                        i18n.language === 'bg' ? 'bg-BG' : 'en-GB',
                        { year: 'numeric', month: 'short', day: 'numeric' }
                      )}
                    </p>
                    <div className="flex gap-2 pt-1">
                      <Button size="sm" onClick={() => handleRun(config)} className="flex-1">
                        {t('savedConfigs.runAnalytics')}
                        <ArrowRight className="h-3.5 w-3.5 ml-1.5" />
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={() => setDeleteTarget(config.id)}
                        aria-label={t('savedConfigs.delete')}
                        title={t('savedConfigs.delete')}
                        className="text-muted-foreground hover:bg-destructive/10 hover:text-destructive"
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

      <Dialog open={!!renameTarget} onOpenChange={open => !open && setRenameTarget(null)}>
        <DialogContent className="max-w-sm">
          <DialogHeader>
            <DialogTitle>{t('savedConfigs.renameTitle')}</DialogTitle>
          </DialogHeader>
          <div className="space-y-1.5">
            <label htmlFor="config-name" className="text-sm font-medium">{t('savedConfigs.configName')}</label>
            <Input
              id="config-name"
              value={newName}
              onChange={e => setNewName(e.target.value)}
              onKeyDown={e => e.key === 'Enter' && handleRename()}
              autoFocus
            />
          </div>
          <DialogFooter className="gap-2">
            <Button variant="outline" size="sm" onClick={() => setRenameTarget(null)}>
              {t('savedConfigs.cancel')}
            </Button>
            <Button size="sm" onClick={handleRename} disabled={!newName.trim() || updateMutation.isPending}>
              {updateMutation.isPending ? t('savedConfigs.saving') : t('savedConfigs.save')}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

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
