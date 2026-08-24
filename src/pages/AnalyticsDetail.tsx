import { useState, useCallback, useMemo } from 'react';
import { useParams, Link, useNavigate, useLocation } from 'react-router-dom';
import DashboardLayout from '@/components/layout/DashboardLayout';
import ConfidenceDot from '@/components/dashboard/ConfidenceDot';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { useCarDetail, useCarGenerations, useCreateAnalyticsConfiguration } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { CarDetailFilters } from '@/services/dashboardApi';
import { Skeleton } from '@/components/ui/skeleton';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import CarFilterFields from '@/components/dashboard/CarFilterFields';
import { ArrowLeft, Fuel, Gauge, TrendingUp, Calendar, SlidersHorizontal, X, HelpCircle, Bookmark } from 'lucide-react';
import { toast } from 'sonner';
import { useTranslation } from 'react-i18next';
import { Tooltip as UITooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import {
  BarChart, Bar, Cell, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  AreaChart, Area, ReferenceLine,
} from 'recharts';
import { Confidence, StatsBlock } from '@/types/dashboard';

const CONFIDENCE_COLOR: Record<Confidence, string> = {
  GREEN: 'hsl(142 71% 45%)',
  AMBER: 'hsl(45 93% 47%)',
  RED: 'hsl(0 84% 60%)',
};

const formatPrice = (price: number) =>
  new Intl.NumberFormat('en-US', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 }).format(price);

const withChartValue = <T extends { dtsMedian: number | null }>(items: T[]): (T & { chartValue: number })[] => {
  const max = items.reduce((m, d) => Math.max(m, d.dtsMedian ?? 0), 0);
  const stub = max > 0 ? Math.max(max * 0.08, 1) : 1;
  return items.map(d => ({ ...d, chartValue: d.dtsMedian ?? stub }));
};

const VelocityTooltip = ({ active, payload, label }: { active?: boolean; payload?: { payload: { dtsMedian: number | null } }[]; label?: string }) => {
  const { t } = useTranslation();
  if (!active || !payload?.length) return null;
  const { dtsMedian } = payload[0].payload;
  return (
    <div
      className="rounded-lg px-3 py-2 text-xs shadow-md"
      style={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)' }}
    >
      <p className="font-medium mb-1" style={{ color: 'hsl(210 40% 98%)' }}>{label}</p>
      {dtsMedian != null ? (
        <p style={{ color: 'hsl(210 40% 98%)' }}>~{dtsMedian} {t('dashboard.days')}</p>
      ) : (
        <p style={{ color: CONFIDENCE_COLOR.RED }}>{t('stats.notEnoughVelocityData')}</p>
      )}
    </div>
  );
};

const InfoTooltip = ({ content }: { content: string }) => (
  <TooltipProvider>
    <UITooltip>
      <TooltipTrigger asChild>
        <HelpCircle className="w-4 h-4 text-muted-foreground/50 hover:text-muted-foreground cursor-help shrink-0 transition-colors" />
      </TooltipTrigger>
      <TooltipContent className="max-w-64 text-xs leading-relaxed">
        {content}
      </TooltipContent>
    </UITooltip>
  </TooltipProvider>
);

const ConfidenceLegend = () => {
  const { t } = useTranslation();
  return (
    <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground mt-2 ml-7">
      <span className="flex items-center gap-1.5">
        <span className="w-2 h-2 rounded-full shrink-0" style={{ backgroundColor: CONFIDENCE_COLOR.GREEN }} />
        {t('analyticsDetail.confidenceHigh')}
      </span>
      <span className="flex items-center gap-1.5">
        <span className="w-2 h-2 rounded-full shrink-0" style={{ backgroundColor: CONFIDENCE_COLOR.AMBER }} />
        {t('analyticsDetail.confidenceMedium')}
      </span>
      <span className="flex items-center gap-1.5">
        <span className="w-2 h-2 rounded-full shrink-0" style={{ backgroundColor: CONFIDENCE_COLOR.RED }} />
        {t('analyticsDetail.confidenceLow')}
      </span>
    </div>
  );
};

interface StatColumnProps {
  label: string;
  info?: string;
  confidence?: Confidence;
  soldCount?: number;
  value: React.ReactNode;
  subtext?: React.ReactNode;
  muted?: boolean;
}

// One column of the headline stat block: a small caps label, a hero number, and
// a quieter secondary line underneath — the numeric hierarchy carries the
// "this is the important one" signal, so no extra chrome is needed around it.
const StatColumn = ({ label, info, confidence, soldCount, value, subtext, muted }: StatColumnProps) => (
  <div className="py-4 lg:py-1 lg:px-6 first:pt-0 last:pb-0 lg:first:pl-0 lg:last:pr-0">
    <div className="flex items-center gap-1.5 mb-2">
      {confidence && soldCount != null && <ConfidenceDot confidence={confidence} soldCount={soldCount} />}
      <span className="text-xs font-semibold uppercase tracking-wide text-muted-foreground">{label}</span>
      {info && <InfoTooltip content={info} />}
    </div>
    {muted ? (
      <p className="text-sm text-muted-foreground">{value}</p>
    ) : (
      <>
        <p className="text-2xl sm:text-3xl font-bold text-foreground tracking-tight tabular-nums">{value}</p>
        {subtext && <p className="text-sm text-muted-foreground mt-1">{subtext}</p>}
      </>
    )}
  </div>
);

const STAT_GRID_COLS: Record<number, string> = {
  1: 'lg:grid-cols-1',
  2: 'lg:grid-cols-2',
  3: 'lg:grid-cols-3',
  4: 'lg:grid-cols-4',
};

// The numbers a dealer actually opens this page for: what it sells for, how long that takes,
// how long the cars that HAVEN'T sold have been waiting, and how far off the asking price is.
// Everything else on the page is supporting detail for these.
const HeadlineStats = ({ stats }: { stats: StatsBlock }) => {
  const { t } = useTranslation();
  const hasPrice = stats.priceMedian != null && stats.priceP25 != null && stats.priceP75 != null;
  const hasDts = stats.dtsMedian != null;
  const hasGap = stats.askingGapPct != null;
  const hasLiveAge = stats.liveDaysListedMedian != null;

  const columns = [
    <StatColumn
      key="price"
      label={t('stats.priceMarket')}
      confidence={stats.priceConfidence}
      soldCount={stats.soldCount}
      value={hasPrice ? formatPrice(stats.priceMedian as number) : t('stats.notEnoughPriceData')}
      subtext={hasPrice ? `${formatPrice(stats.priceP25 as number)} – ${formatPrice(stats.priceP75 as number)}` : undefined}
      muted={!hasPrice}
    />,
    <StatColumn
      key="dts"
      label={t('analyticsDetail.avgDaysOnMarket')}
      confidence={stats.dtsConfidence}
      soldCount={stats.soldCount}
      value={hasDts ? <>~{stats.dtsMedian} {t('dashboard.days')}</> : t('stats.notEnoughVelocityData')}
      subtext={hasDts ? `${stats.dtsP25}–${stats.dtsP75} ${t('dashboard.days')}` : undefined}
      muted={!hasDts}
    />,
  ];

  // Sits next to days-to-sell rather than replacing it: that one counts only cars that sold,
  // so on its own it silently omits everything still stuck on the market. Its own column
  // because the two are measured over different populations and must not read as one range.
  if (hasLiveAge) {
    columns.push(
      <StatColumn
        key="liveAge"
        label={t('analyticsDetail.liveAgeLabel')}
        info={t('analyticsDetail.liveAgeInfo', {
          count: stats.activeCount,
          median: stats.liveDaysListedMedian,
        })}
        value={<>~{stats.liveDaysListedMedian} {t('dashboard.days')}</>}
        subtext={
          stats.liveDaysListedP75 != null
            ? t('analyticsDetail.liveAgeSubtext', { p75: stats.liveDaysListedP75 })
            : undefined
        }
      />
    );
  }

  if (hasGap) {
    columns.push(
      <StatColumn
        key="gap"
        label={t('analyticsDetail.askingGapLabel')}
        info={t('stats.askingGap', { pct: stats.askingGapPct })}
        value={`${(stats.askingGapPct as number) > 0 ? '+' : ''}${stats.askingGapPct}%`}
        subtext={t('analyticsDetail.askingGapSubtext')}
      />
    );
  }

  return (
    <div className="card-glass p-5 sm:p-7 animate-fade-in">
      <div
        className={`grid grid-cols-1 ${STAT_GRID_COLS[columns.length]} divide-y lg:divide-y-0 lg:divide-x divide-border/60`}
      >
        {columns}
      </div>
    </div>
  );
};

const NUMERIC_FILTER_KEYS = ['minPs', 'maxPs', 'minYear', 'maxYear', 'minKm', 'maxKm'] as const;

/** Reads `?minPs=…&fuel=…` into filters. Returns null when the URL carries none at all. */
const filtersFromSearch = (search: string): CarDetailFilters | null => {
  const params = new URLSearchParams(search);
  const filters: CarDetailFilters = {};

  NUMERIC_FILTER_KEYS.forEach(key => {
    const raw = params.get(key);
    if (raw == null || raw === '') return;
    const parsed = Number(raw);
    if (Number.isFinite(parsed)) filters[key] = parsed;
  });
  const fuel = params.get('fuel');
  if (fuel) filters.fuel = fuel;
  const gearbox = params.get('gearbox');
  if (gearbox) filters.gearbox = gearbox;
  const awd = params.get('allWheelDrive');
  if (awd === 'true' || awd === 'false') filters.allWheelDrive = awd === 'true';

  return Object.keys(filters).length > 0 ? filters : null;
};

const AnalyticsDetail = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const location = useLocation();
  const { make = '', model = '', generation = '' } = useParams();

  // Filters may arrive two ways: router state (in-app navigation that already holds the
  // object) or the query string. The query string wins because it is the shareable,
  // refresh-surviving form — the garage's "open analytics" link builds one so the page the
  // dealer lands on shows exactly the slice their car's verdict was scored against.
  const initialFilters = useMemo(
    () => filtersFromSearch(location.search)
      ?? (location.state as { filters?: CarDetailFilters } | null)?.filters
      ?? {},
    // deliberately snapshot-once: after mount, filter state is owned by this component
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );
  const [filters, setFilters] = useState<CarDetailFilters>(initialFilters);
  const [draft, setDraft] = useState<CarDetailFilters>(initialFilters);
  const [saveOpen, setSaveOpen] = useState(false);
  const [configName, setConfigName] = useState('');
  const [failedImageUrl, setFailedImageUrl] = useState<string | null>(null);
  const createConfig = useCreateAnalyticsConfiguration();

  const { data, isLoading, error } = useCarDetail(make, model, generation, filters);
  const { data: generationsCatalog } = useCarGenerations();

  const title = `${decodeURIComponent(make)} ${decodeURIComponent(model)} – ${decodeURIComponent(generation)}`;

  // Exact generation photo when set; otherwise any photo from the same model (per-model
  // images for now). No image (or a broken link) renders nothing at all.
  const modelGenerations = generationsCatalog?.[decodeURIComponent(make)]?.[decodeURIComponent(model)] ?? [];
  const imageUrl =
    modelGenerations.find(g => g.generation === decodeURIComponent(generation) && g.imageUrl)?.imageUrl ??
    modelGenerations.find(g => g.imageUrl)?.imageUrl ??
    null;

  const applyFilters = useCallback(() => {
    setFilters({ ...draft });
  }, [draft]);

  const clearFilters = useCallback(() => {
    setDraft({});
    setFilters({});
  }, []);

  const handleSaveConfig = async () => {
    if (!configName.trim()) return;
    try {
      await createConfig.mutateAsync({
        configurationName: configName.trim(),
        make: decodeURIComponent(make),
        model: decodeURIComponent(model),
        generation: decodeURIComponent(generation),
        ...filters,
      });
      toast.success(t('savedConfigs.savedSuccess'));
      setSaveOpen(false);
      setConfigName('');
    } catch (err) {
      if (!isSessionExpiredError(err)) {
        toast.error(t('savedConfigs.failedToSave'));
      }
    }
  };

  const hasActiveFilters = Object.values(filters).some(v => v != null && v !== '');

  const avgSoldUnits = data?.soldUnitsWeeklyTrend.length
    ? Math.round(data.soldUnitsWeeklyTrend.reduce((s, d) => s + d.soldUnits, 0) / data.soldUnitsWeeklyTrend.length)
    : 0;

  const trendDir = (() => {
    const trend = data?.soldUnitsWeeklyTrend ?? [];
    if (trend.length < 6) return 'stable' as const;
    const last3 = trend.slice(-3).reduce((s, d) => s + d.soldUnits, 0) / 3;
    const prev3 = trend.slice(-6, -3).reduce((s, d) => s + d.soldUnits, 0) / 3;
    if (prev3 === 0) return 'stable' as const;
    if (last3 > prev3 * 1.05) return 'up' as const;
    if (last3 < prev3 * 0.95) return 'down' as const;
    return 'stable' as const;
  })();

  return (
    <DashboardLayout>
      <div className="max-w-7xl mx-auto space-y-6 sm:space-y-8">
        <div className="flex flex-col gap-4 animate-fade-in">
          <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-4">
            <div>
              <Link to="/" className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground mb-2 transition-colors">
                <ArrowLeft className="w-4 h-4" /> {t('analytics.backToDashboard')}
              </Link>
              <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{title}</h1>
              {data && (
                <p className="text-muted-foreground mt-1">
                  {data.startYear}–{data.endYear ?? t('common.present')}
                </p>
              )}
            </div>
            {imageUrl && failedImageUrl !== imageUrl && (
              <img
                src={imageUrl}
                alt={title}
                loading="lazy"
                onError={() => setFailedImageUrl(imageUrl)}
                className="w-full sm:w-64 h-44 sm:h-36 object-cover rounded-xl border border-border/60 shadow-md shrink-0"
              />
            )}
          </div>
          <div className="flex items-center gap-3">
            <Button
              variant="outline"
              size="sm"
              onClick={() => navigate('/analytics')}
              className="h-9 px-4 bg-background/50 border-border/60 hover:bg-accent/10"
            >
              <ArrowLeft className="w-4 h-4 mr-2" />
              {t('analyticsDetail.backToAnalytics')}
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setSaveOpen(true)}
              className="h-9 px-4 bg-background/50 border-border/60 hover:bg-accent/10"
            >
              <Bookmark className="w-4 h-4 mr-2" />
              {t('savedConfigs.saveConfig')}
            </Button>
          </div>
          <Dialog open={saveOpen} onOpenChange={setSaveOpen}>
            <DialogContent className="max-w-sm">
              <DialogHeader>
                <DialogTitle>{t('savedConfigs.saveConfigTitle')}</DialogTitle>
              </DialogHeader>
              <div className="pt-2 space-y-3">
                <div className="space-y-1.5">
                  <label className="text-sm font-medium">{t('savedConfigs.configName')}</label>
                  <Input
                    placeholder={t('savedConfigs.configNamePlaceholder')}
                    value={configName}
                    onChange={e => setConfigName(e.target.value)}
                    onKeyDown={e => e.key === 'Enter' && handleSaveConfig()}
                    autoFocus
                  />
                </div>
                <div className="flex justify-end gap-2 pt-1">
                  <Button variant="outline" size="sm" onClick={() => setSaveOpen(false)}>
                    {t('savedConfigs.cancel')}
                  </Button>
                  <Button
                    size="sm"
                    onClick={handleSaveConfig}
                    disabled={!configName.trim() || createConfig.isPending}
                  >
                    {createConfig.isPending ? t('savedConfigs.saving') : t('savedConfigs.save')}
                  </Button>
                </div>
              </div>
            </DialogContent>
          </Dialog>
        </div>

        {/* Filters — always visible */}
        <div className="card-glass p-4 sm:p-6 animate-fade-in">
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center gap-2">
              <SlidersHorizontal className="w-5 h-5 text-primary" />
              <h2 className="text-base sm:text-lg font-semibold text-foreground">
                {t('analyticsDetail.filters')}
              </h2>
              {hasActiveFilters && (
                <span className="px-2 py-0.5 text-xs rounded-full bg-primary/15 text-primary border border-primary/25 font-medium">
                  {t('analyticsDetail.active')}
                </span>
              )}
            </div>
            {hasActiveFilters && (
              <button onClick={clearFilters} className="text-xs text-muted-foreground hover:text-foreground flex items-center gap-1 transition-colors">
                <X className="w-3 h-3" /> {t('analyticsDetail.clearAll')}
              </button>
            )}
          </div>

          <CarFilterFields filters={draft} onChange={patch => setDraft(d => ({ ...d, ...patch }))} />

          <div className="flex justify-end mt-4 pt-3 border-t border-border/40">
            <Button onClick={applyFilters} size="sm" className="px-6 h-9">{t('analyticsDetail.apply')}</Button>
          </div>
        </div>

        {error && (
          <div className="text-center py-12">
            <p className="text-destructive text-lg">{t('analyticsDetail.failedToLoad')}</p>
            <p className="text-muted-foreground mt-2">{error.message}</p>
          </div>
        )}

        {isLoading && (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 sm:gap-6">
            {[...Array(4)].map((_, i) => (
              <div key={i} className="card-glass p-4 sm:p-6">
                <Skeleton className="h-6 w-40 mb-4" />
                <Skeleton className="h-48 sm:h-64 w-full" />
              </div>
            ))}
          </div>
        )}

        {data && (
          <>
            {/* Headline stats */}
            <HeadlineStats stats={data.stats} />

            {/* Fuel & Gearbox Stats */}
            <div className="card-glass p-4 sm:p-6 animate-fade-in">
              <div className="flex items-center gap-2 mb-4 sm:mb-6">
                <Fuel className="w-5 h-5 text-primary" />
                <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.fuelGearboxStats')}</h2>
              </div>
              {(() => {
                // A single sold car isn't a breakdown, it's an anecdote — rows need at
                // least 2 sold to be worth showing per fuel/gearbox combination.
                const rows = data.fuelGearboxStats.filter(s => s.stats.soldCount >= 2);
                return rows.length === 0 ? (
                  <p className="text-sm text-muted-foreground py-6 text-center">{t('analyticsDetail.fuelGearboxEmpty')}</p>
                ) : (
                  <div className="overflow-x-auto -mx-4 sm:mx-0">
                    <table className="w-full text-sm min-w-[560px]">
                      <thead>
                        <tr className="border-b border-border">
                          <th className="text-left py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.fuel')}</th>
                          <th className="text-left py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.gearbox')}</th>
                          <th className="text-right py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('soldPerformance.soldUnits')}</th>
                          <th className="text-right py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.avgPrice')}</th>
                          <th className="text-right py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.avgDaysOnMarket')}</th>
                        </tr>
                      </thead>
                      <tbody>
                        {rows.map((s, i) => (
                          <tr key={i} className="border-b border-border/50 hover:bg-accent/5 transition-colors">
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-foreground">{t(`fuel.${s.fuelType?.toLowerCase()}`, { defaultValue: s.fuelType })}</td>
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-foreground capitalize">{s.gearbox}</td>
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground">{s.stats.soldCount}</td>
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground">
                              {s.stats.priceMedian != null ? `€${s.stats.priceMedian.toLocaleString()}` : (
                                <span className="text-muted-foreground text-xs">{t('stats.notEnoughPriceData')}</span>
                              )}
                            </td>
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground">
                              <div className="flex items-center justify-end gap-2">
                                {s.stats.dtsMedian != null ? (
                                  <span>~{s.stats.dtsMedian} {t('dashboard.days')}</span>
                                ) : (
                                  <span className="text-muted-foreground text-xs">{t('stats.notEnoughVelocityData')}</span>
                                )}
                                <ConfidenceDot confidence={s.stats.dtsConfidence} soldCount={s.stats.soldCount} />
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                );
              })()}
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 sm:gap-6">
              {/* Velocity by Price */}
              <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '100ms' }}>
                <div className="mb-4 sm:mb-5">
                  <div className="flex items-center gap-2">
                    <TrendingUp className="w-5 h-5 text-primary shrink-0" />
                    <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.velocityByPrice')}</h2>
                    <InfoTooltip content={t('analyticsDetail.velocityByPriceInfo')} />
                  </div>
                  <p className="text-xs text-muted-foreground mt-1 ml-7">{t('analyticsDetail.velocityByPriceDesc')}</p>
                  <ConfidenceLegend />
                  {data.priceSweetSpot && (
                    <p className="text-xs text-primary mt-2 ml-7">
                      ★ {t('stats.sweetSpotPrice', { bucket: data.priceSweetSpot.bucket, dtsMedian: data.priceSweetSpot.dtsMedian })}
                    </p>
                  )}
                </div>
                {data.velocityByPrice.length === 0 ? (
                  <div className="flex items-center justify-center h-[250px] text-sm text-muted-foreground">
                    {t('analyticsDetail.notEnoughData')}
                  </div>
                ) : (
                  <ResponsiveContainer width="100%" height={250}>
                    <BarChart data={withChartValue(data.velocityByPrice)}>
                      <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                      <XAxis dataKey="priceBucket" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                      <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                      <Tooltip content={<VelocityTooltip />} />
                      <Bar dataKey="chartValue" name={t('analyticsDetail.avgDays')} radius={[4, 4, 0, 0]}>
                        {withChartValue(data.velocityByPrice).map((entry, i) => (
                          <Cell key={i} fill={CONFIDENCE_COLOR[entry.confidence]} fillOpacity={entry.dtsMedian == null ? 0.55 : 1} />
                        ))}
                      </Bar>
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </div>

              {/* Velocity by Mileage */}
              <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '200ms' }}>
                <div className="mb-4 sm:mb-5">
                  <div className="flex items-center gap-2">
                    <Gauge className="w-5 h-5 text-primary shrink-0" />
                    <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.velocityByMileage')}</h2>
                    <InfoTooltip content={t('analyticsDetail.velocityByMileageInfo')} />
                  </div>
                  <p className="text-xs text-muted-foreground mt-1 ml-7">{t('analyticsDetail.velocityByMileageDesc')}</p>
                  <ConfidenceLegend />
                  {data.mileageSweetSpot && (
                    <p className="text-xs text-primary mt-2 ml-7">
                      ★ {t('stats.sweetSpotMileage', { bucket: data.mileageSweetSpot.bucket, dtsMedian: data.mileageSweetSpot.dtsMedian })}
                    </p>
                  )}
                </div>
                {data.velocityByMileage.length === 0 ? (
                  <div className="flex items-center justify-center h-[250px] text-sm text-muted-foreground">
                    {t('analyticsDetail.notEnoughData')}
                  </div>
                ) : (
                  <ResponsiveContainer width="100%" height={250}>
                    <BarChart data={withChartValue(data.velocityByMileage)}>
                      <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                      <XAxis dataKey="mileageRange" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                      <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                      <Tooltip content={<VelocityTooltip />} />
                      <Bar dataKey="chartValue" name={t('analyticsDetail.avgDays')} radius={[4, 4, 0, 0]}>
                        {withChartValue(data.velocityByMileage).map((entry, i) => (
                          <Cell key={i} fill={CONFIDENCE_COLOR[entry.confidence]} fillOpacity={entry.dtsMedian == null ? 0.55 : 1} />
                        ))}
                      </Bar>
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </div>
            </div>

            {/* Sold Units Trend */}
            <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '300ms' }}>
              <div className="mb-4 sm:mb-5">
                <div className="flex items-center gap-2">
                  <Calendar className="w-5 h-5 text-primary shrink-0" />
                  <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.soldUnitsTrend')}</h2>
                  <InfoTooltip content={t('analyticsDetail.soldUnitsTrendInfo')} />
                  {trendDir === 'up' && (
                    <span className="ml-auto flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border font-medium whitespace-nowrap bg-green-500/10 text-green-400 border-green-500/20">
                      <TrendingUp className="w-3 h-3" />
                      {t('analyticsDetail.trend_up')}
                    </span>
                  )}
                </div>
                <p className="text-xs text-muted-foreground mt-1 ml-7">{t('analyticsDetail.soldUnitsTrendDesc')}</p>
              </div>
              <ResponsiveContainer width="100%" height={260}>
                <AreaChart data={data.soldUnitsWeeklyTrend} margin={{ top: 4, right: 4, left: 0, bottom: 0 }}>
                  <defs>
                    <linearGradient id="soldUnitsFill" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="hsl(199 89% 48%)" stopOpacity={0.3} />
                      <stop offset="95%" stopColor="hsl(199 89% 48%)" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                  <XAxis dataKey="weekStart" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                  <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                  <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                  <ReferenceLine
                    y={avgSoldUnits}
                    stroke="hsl(215 20% 55%)"
                    strokeDasharray="4 4"
                    label={{ value: t('analyticsDetail.avg'), position: 'insideTopRight', fill: 'hsl(215 20% 55%)', fontSize: 10 }}
                  />
                  <Area
                    type="monotone"
                    dataKey="soldUnits"
                    name={t('analyticsDetail.soldUnits')}
                    stroke="hsl(199 89% 48%)"
                    strokeWidth={2}
                    fill="url(#soldUnitsFill)"
                    dot={{ r: 3, fill: 'hsl(199 89% 48%)', strokeWidth: 0 }}
                    activeDot={{ r: 5, fill: 'hsl(199 89% 48%)', stroke: 'hsl(222 47% 8%)', strokeWidth: 2 }}
                  />
                </AreaChart>
              </ResponsiveContainer>
            </div>
          </>
        )}
      </div>
    </DashboardLayout>
  );
};

export default AnalyticsDetail;
