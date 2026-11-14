import { useState, useCallback, useMemo } from 'react';
import { useParams, Link, useLocation } from 'react-router-dom';
import DashboardLayout from '@/components/layout/DashboardLayout';
import ConfidenceBars from '@/components/dashboard/ConfidenceBars';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { useCarDetail, useCarGenerations, useCreateAnalyticsConfiguration } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { CarDetailFilters } from '@/services/dashboardApi';
import { Skeleton } from '@/components/ui/skeleton';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import CarFilterFields from '@/components/dashboard/CarFilterFields';
import ModelDepthStrip from '@/components/market/ModelDepthStrip';
import { ChevronRight, Fuel, Gauge, TrendingUp, TrendingDown, Minus, Calendar, SlidersHorizontal, X, HelpCircle, Bookmark } from 'lucide-react';
import { toast } from 'sonner';
import { useTranslation } from 'react-i18next';
import { Tooltip as UITooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import {
  BarChart, Bar, Cell, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  AreaChart, Area, ReferenceLine,
} from 'recharts';
import { Confidence, StatsBlock, SoldUnitsWeeklyTrend } from '@/types/dashboard';
import { formatEur, formatMake, formatShortDate, fuelKey, gearboxKey, sortByBucket } from '@/lib/format';
import { askingGapText } from '@/lib/marketCopy';
import { buildFilterChips } from '@/lib/filterChips';

/**
 * Bars are one colour: the height is the message. How much data sits behind a bar is shown by how
 * solid it is (full, faded, or an empty dashed slot), never by green / amber / red, which read as
 * good and bad buckets rather than well- and thinly-evidenced ones.
 */
const BAR_COLOR = 'hsl(var(--primary))';
const BAR_OPACITY: Record<Confidence, number> = { GREEN: 1, AMBER: 0.4, RED: 0.4 };
const NO_DATA_COLOR = 'hsl(var(--muted-foreground))';

const AXIS_TICK = { fill: 'hsl(var(--muted-foreground))', fontSize: 12 };

/**
 * Buckets ordered along the axis (cheapest / lowest mileage first) — they used to arrive grouped
 * by confidence, so the x-axis read 12–14k, 9–10k, 10–12k, 7–8k… A bucket with no data keeps a
 * short stub so its slot is still visible, but is drawn as an empty outline, not a real bar.
 */
const toChartRows = <T extends { dtsMedian: number | null }>(items: T[], labelOf: (item: T) => string) => {
  const sorted = sortByBucket(items, labelOf);
  const max = sorted.reduce((m, d) => Math.max(m, d.dtsMedian ?? 0), 0);
  const stub = max > 0 ? Math.max(max * 0.08, 1) : 1;
  return sorted.map(d => ({ ...d, chartValue: d.dtsMedian ?? stub }));
};

/**
 * The fastest bucket among those with solid data. The API's own pick could land on an amber
 * "limited data" bucket, so the headline claim rested on the weakest bar in the chart.
 */
const fastestReliable = <T extends { dtsMedian: number | null; confidence: Confidence }>(
  items: T[],
  labelOf: (item: T) => string,
): { bucket: string; dtsMedian: number } | null => {
  const best = items
    .filter(d => d.confidence === 'GREEN' && d.dtsMedian != null)
    .sort((a, b) => (a.dtsMedian as number) - (b.dtsMedian as number))[0];
  return best ? { bucket: labelOf(best), dtsMedian: best.dtsMedian as number } : null;
};

const DAY_MS = 24 * 60 * 60 * 1000;

/** A week that hasn't ended yet always looks like a collapse in sales; flag it so it can be drawn as such. */
const isPartialWeek = (weekStart: string) => new Date(weekStart).getTime() + 7 * DAY_MS > Date.now();

interface TrendRow extends SoldUnitsWeeklyTrend {
  complete: number | null;
  partial: number | null;
}

const toTrendRows = (trend: SoldUnitsWeeklyTrend[]): TrendRow[] => {
  const lastPartial = trend.length > 0 && isPartialWeek(trend[trend.length - 1].weekStart);
  return trend.map((d, i) => {
    const isLast = i === trend.length - 1;
    const isBridge = i === trend.length - 2;
    return {
      ...d,
      complete: lastPartial && isLast ? null : d.soldUnits,
      // The dashed segment runs from the last full week into the partial one.
      partial: lastPartial && (isLast || isBridge) ? d.soldUnits : null,
    };
  });
};

const VelocityTooltip = ({ active, payload, label }: { active?: boolean; payload?: { payload: { dtsMedian: number | null } }[]; label?: string }) => {
  const { t } = useTranslation();
  if (!active || !payload?.length) return null;
  const { dtsMedian } = payload[0].payload;
  return (
    <div
      className="rounded-lg px-3 py-2 text-xs shadow-md"
      style={{ backgroundColor: 'hsl(var(--popover))', border: '1px solid hsl(var(--border))' }}
    >
      <p className="font-medium mb-1" style={{ color: 'hsl(var(--popover-foreground))' }}>{label}</p>
      {dtsMedian != null ? (
        <p style={{ color: 'hsl(var(--popover-foreground))' }}>~{dtsMedian} {t('dashboard.days')}</p>
      ) : (
        <p style={{ color: 'hsl(var(--muted-foreground))' }}>{t('stats.notEnoughVelocityData')}</p>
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
        <span className="w-2.5 h-2.5 rounded-sm shrink-0 bg-primary" />
        {t('analyticsDetail.confidenceHigh')}
      </span>
      <span className="flex items-center gap-1.5">
        <span className="w-2.5 h-2.5 rounded-sm shrink-0 bg-primary/40" />
        {t('analyticsDetail.confidenceMedium')}
      </span>
      <span className="flex items-center gap-1.5">
        <span className="w-2.5 h-2.5 rounded-sm shrink-0 border border-dashed border-muted-foreground" />
        {t('analyticsDetail.confidenceLow')}
      </span>
    </div>
  );
};

const TrendTooltip = ({ active, payload }: { active?: boolean; payload?: { payload: TrendRow }[] }) => {
  const { t } = useTranslation();
  if (!active || !payload?.length) return null;
  const row = payload[0].payload;
  return (
    <div
      className="rounded-lg px-3 py-2 text-xs shadow-md"
      style={{ backgroundColor: 'hsl(var(--popover))', border: '1px solid hsl(var(--border))', color: 'hsl(var(--popover-foreground))' }}
    >
      <p className="font-medium mb-1">{formatShortDate(row.weekStart)}</p>
      <p>{row.soldUnits} {t('analyticsDetail.soldUnits').toLowerCase()}</p>
      {isPartialWeek(row.weekStart) && <p className="opacity-70 italic mt-0.5">{t('analyticsDetail.partialWeek')}</p>}
    </div>
  );
};

const TREND_BADGE = {
  up: { icon: TrendingUp, key: 'analyticsDetail.trend_up', className: 'bg-green-500/10 text-green-600 dark:text-green-400 border-green-500/20' },
  down: { icon: TrendingDown, key: 'analyticsDetail.trend_down', className: 'bg-red-500/10 text-red-600 dark:text-red-400 border-red-500/20' },
  stable: { icon: Minus, key: 'analyticsDetail.trend_stable', className: 'bg-muted text-muted-foreground border-border' },
} as const;

// Only "up" used to get a badge, so a falling model just looked unlabelled.
const TrendBadge = ({ dir }: { dir: keyof typeof TREND_BADGE }) => {
  const { t } = useTranslation();
  const { icon: Icon, key, className } = TREND_BADGE[dir];
  return (
    <span className={`ml-auto flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border font-medium whitespace-nowrap ${className}`}>
      <Icon className="w-3 h-3" />
      {t(key)}
    </span>
  );
};

interface VelocityChartCardProps {
  icon: React.ReactNode;
  title: string;
  info: string;
  description: string;
  sweetSpot: string | null;
  rows: { dtsMedian: number | null; confidence: Confidence; chartValue: number }[];
  dataKey: 'priceBucket' | 'mileageRange';
  delay: number;
}

const VelocityChartCard = ({ icon, title, info, description, sweetSpot, rows, dataKey, delay }: VelocityChartCardProps) => {
  const { t } = useTranslation();
  return (
    <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: `${delay}ms` }}>
      <div className="mb-4 sm:mb-5">
        <div className="flex items-center gap-2">
          {icon}
          <h2 className="text-base sm:text-lg font-semibold text-foreground">{title}</h2>
          <InfoTooltip content={info} />
        </div>
        <p className="text-xs text-muted-foreground mt-1 ml-7">{description}</p>
        <ConfidenceLegend />
        {sweetSpot && <p className="text-xs text-primary mt-2 ml-7">★ {sweetSpot}</p>}
      </div>
      {rows.length === 0 ? (
        <div className="flex items-center justify-center h-[250px] text-sm text-muted-foreground">
          {t('analyticsDetail.notEnoughData')}
        </div>
      ) : (
        <ResponsiveContainer width="100%" height={250}>
          <BarChart data={rows}>
            <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" vertical={false} />
            <XAxis dataKey={dataKey} tick={AXIS_TICK} angle={-35} textAnchor="end" height={52} interval={0} />
            <YAxis
              tick={AXIS_TICK}
              width={44}
              label={{ value: t('analyticsDetail.axisDays'), angle: -90, position: 'insideLeft', fill: 'hsl(var(--muted-foreground))', fontSize: 11, dx: 6 }}
            />
            <Tooltip content={<VelocityTooltip />} cursor={{ fill: 'hsl(var(--muted-foreground) / 0.08)' }} />
            <Bar dataKey="chartValue" name={t('analyticsDetail.avgDays')} radius={[4, 4, 0, 0]}>
              {rows.map((entry, i) =>
                entry.dtsMedian == null ? (
                  // No data is not a short bar: an empty dashed slot keeps the bucket on the axis
                  // without suggesting a value.
                  <Cell key={i} fill="transparent" stroke={NO_DATA_COLOR} strokeDasharray="3 3" strokeOpacity={0.7} />
                ) : (
                  <Cell key={i} fill={BAR_COLOR} fillOpacity={BAR_OPACITY[entry.confidence]} />
                ),
              )}
            </Bar>
          </BarChart>
        </ResponsiveContainer>
      )}
    </div>
  );
};

interface StatColumnProps {
  label: string;
  info?: string;
  confidence?: Confidence;
  value: React.ReactNode;
  subtext?: React.ReactNode;
  muted?: boolean;
}

// One column of the headline stat block: a small caps label, a hero number, and
// a quieter secondary line underneath — the numeric hierarchy carries the
// "this is the important one" signal, so no extra chrome is needed around it.
const StatColumn = ({ label, info, confidence, value, subtext, muted }: StatColumnProps) => (
  <div className="py-4 lg:py-1 lg:px-6 first:pt-0 last:pb-0 lg:first:pl-0 lg:last:pr-0">
    <div className="flex items-center gap-1.5 mb-2">
      {confidence && <ConfidenceBars confidence={confidence} />}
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

  const columns = [
    <StatColumn
      key="price"
      label={t('stats.priceMarket')}
      confidence={stats.priceConfidence}
      value={hasPrice ? formatEur(stats.priceMedian) : t('stats.notEnoughPriceData')}
      subtext={hasPrice ? `${formatEur(stats.priceP25)} – ${formatEur(stats.priceP75)}` : undefined}
      muted={!hasPrice}
    />,
    <StatColumn
      key="dts"
      label={t('analyticsDetail.avgDaysOnMarket')}
      confidence={stats.dtsConfidence}
      value={hasDts ? <>~{stats.dtsMedian} {t('dashboard.days')}</> : t('stats.notEnoughVelocityData')}
      subtext={hasDts ? `${stats.dtsP25}–${stats.dtsP75} ${t('dashboard.days')}` : undefined}
      muted={!hasDts}
    />,
  ];

  // Sits next to days-to-sell rather than replacing it: that one counts only cars that sold,
  // so on its own it silently omits everything still stuck on the market. Its own column
  // because the two are measured over different populations and must not read as one figure.
  if (stats.staleSharePct != null) {
    columns.push(
      <StatColumn
        key="staleShare"
        label={t('analyticsDetail.staleShareLabel')}
        info={t('analyticsDetail.staleShareInfo', { days: stats.staleAfterDays })}
        value={`${stats.staleSharePct}%`}
        subtext={t('analyticsDetail.staleShareSubtext', { days: stats.staleAfterDays })}
      />
    );
  }

  if (hasGap) {
    columns.push(
      <StatColumn
        key="gap"
        label={t('analyticsDetail.askingGapLabel')}
        info={askingGapText(t, stats.askingGapPct as number)}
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
  const [filtersOpen, setFiltersOpen] = useState(false);
  const [configName, setConfigName] = useState('');
  const [failedImageUrl, setFailedImageUrl] = useState<string | null>(null);
  const createConfig = useCreateAnalyticsConfiguration();

  const { data, isLoading, error } = useCarDetail(make, model, generation, filters);
  const { data: generationsCatalog } = useCarGenerations();

  const title = `${formatMake(decodeURIComponent(make))} ${decodeURIComponent(model)} – ${decodeURIComponent(generation)}`;

  // Exact generation photo when set; otherwise any photo from the same model (per-model
  // images for now). No image (or a broken link) renders nothing at all.
  const modelGenerations = generationsCatalog?.[decodeURIComponent(make)]?.[decodeURIComponent(model)] ?? [];
  const imageUrl =
    modelGenerations.find(g => g.generation === decodeURIComponent(generation) && g.imageUrl)?.imageUrl ??
    modelGenerations.find(g => g.imageUrl)?.imageUrl ??
    null;

  const applyFilters = useCallback(() => {
    setFilters({ ...draft });
    setFiltersOpen(false);
  }, [draft]);

  const clearFilters = useCallback(() => {
    setDraft({});
    setFilters({});
  }, []);

  const CHIP_KEYS: Record<string, (keyof CarDetailFilters)[]> = {
    ps: ['minPs', 'maxPs'],
    year: ['minYear', 'maxYear'],
    km: ['minKm', 'maxKm'],
    fuel: ['fuel'],
    gearbox: ['gearbox'],
    awd: ['allWheelDrive'],
  };

  // Removing a chip applies at once — it is a single, obvious change, not a draft to confirm.
  const removeChip = (chipKey: string) => {
    const next = { ...filters };
    CHIP_KEYS[chipKey]?.forEach(k => delete next[k]);
    setFilters(next);
    setDraft(next);
  };

  const filterChips = buildFilterChips(filters, t);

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

  // Averages and the trend verdict only count finished weeks; the running one is always short.
  const completeWeeks = (data?.soldUnitsWeeklyTrend ?? []).filter(d => !isPartialWeek(d.weekStart));
  const hasPartialWeek = completeWeeks.length < (data?.soldUnitsWeeklyTrend.length ?? 0);

  const avgSoldUnits = completeWeeks.length
    ? Math.round(completeWeeks.reduce((s, d) => s + d.soldUnits, 0) / completeWeeks.length)
    : 0;

  const priceRows = data ? toChartRows(data.velocityByPrice, d => d.priceBucket) : [];
  const mileageRows = data ? toChartRows(data.velocityByMileage, d => d.mileageRange) : [];
  const priceSweetSpot = data ? fastestReliable(data.velocityByPrice, d => d.priceBucket) : null;
  const mileageSweetSpot = data ? fastestReliable(data.velocityByMileage, d => d.mileageRange) : null;
  const trendRows = data ? toTrendRows(data.soldUnitsWeeklyTrend) : [];

  const trendDir = (() => {
    const trend = completeWeeks;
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
              {/* One breadcrumb instead of two competing back links ("to dashboard", "to analyses"). */}
              <nav aria-label="breadcrumb" className="flex flex-wrap items-center gap-1 text-sm text-muted-foreground mb-2">
                <Link to="/analytics" className="hover:text-foreground transition-colors">{t('nav.advancedAnalytics')}</Link>
                <ChevronRight className="w-3.5 h-3.5" aria-hidden />
                <span>{formatMake(decodeURIComponent(make))} {decodeURIComponent(model)}</span>
                <ChevronRight className="w-3.5 h-3.5" aria-hidden />
                <span className="text-foreground" aria-current="page">{decodeURIComponent(generation)}</span>
              </nav>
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

        {/* Filters: the applied slice as removable chips; the full form only on demand. It used
            to repeat the whole nine-field form from the search page above every result. */}
        <div className="card-glass p-4 sm:p-5 animate-fade-in">
          <div className="flex flex-wrap items-center gap-2">
            <SlidersHorizontal className="w-4 h-4 text-primary shrink-0" />
            <span className="text-sm font-semibold text-foreground mr-1">{t('analyticsDetail.filters')}:</span>
            {filterChips.length === 0 ? (
              <span className="text-sm text-muted-foreground">{t('analyticsDetail.noFiltersApplied')}</span>
            ) : (
              filterChips.map(chip => (
                <span
                  key={chip.key}
                  className="inline-flex items-center gap-1 pl-2.5 pr-1 py-0.5 rounded-full text-xs bg-primary/10 text-primary border border-primary/20 font-medium"
                >
                  {chip.label}
                  <button
                    type="button"
                    onClick={() => removeChip(chip.key)}
                    aria-label={`${t('analyticsDetail.clearAll')}: ${chip.label}`}
                    className="rounded-full p-0.5 hover:bg-primary/20"
                  >
                    <X className="w-3 h-3" />
                  </button>
                </span>
              ))
            )}
            {hasActiveFilters && (
              <button onClick={clearFilters} className="text-xs text-muted-foreground hover:text-foreground transition-colors">
                {t('analyticsDetail.clearAll')}
              </button>
            )}
            <Button
              variant="outline"
              size="sm"
              onClick={() => {
                setDraft(filters);
                setFiltersOpen(o => !o);
              }}
              aria-expanded={filtersOpen}
              className="ml-auto h-8"
            >
              {filtersOpen ? t('analyticsDetail.hideFilters') : t('analyticsDetail.editFilters')}
            </Button>
          </div>

          {filtersOpen && (
            <div className="mt-4 pt-4 border-t border-border/40">
              <CarFilterFields
                filters={draft}
                onChange={patch => setDraft(d => ({ ...d, ...patch }))}
                yearRange={data ? [data.startYear, data.endYear] : undefined}
              />
              <div className="flex justify-end mt-4">
                <Button onClick={applyFilters} size="sm" className="px-6 h-9">{t('analyticsDetail.apply')}</Button>
              </div>
            </div>
          )}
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

            {/* National imports and supply cover: model level (МВР has no generation), so labelled as
                such and kept out of the generation's own headline numbers above. */}
            <ModelDepthStrip make={decodeURIComponent(make)} model={decodeURIComponent(model)} />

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
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-foreground">
                              {s.fuelType ? t(`fuel.${fuelKey(s.fuelType)}`, { defaultValue: s.fuelType }) : '—'}
                            </td>
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-foreground">
                              {s.gearbox ? t(`gearbox.${gearboxKey(s.gearbox)}`, { defaultValue: s.gearbox }) : '—'}
                            </td>
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground tabular-nums">{s.stats.soldCount}</td>
                            <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground tabular-nums">
                              {s.stats.priceMedian != null ? formatEur(s.stats.priceMedian) : (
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
                                <ConfidenceBars confidence={s.stats.dtsConfidence} />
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
              <VelocityChartCard
                icon={<TrendingUp className="w-5 h-5 text-primary shrink-0" />}
                title={t('analyticsDetail.velocityByPrice')}
                info={t('analyticsDetail.velocityByPriceInfo')}
                description={t('analyticsDetail.velocityByPriceDesc')}
                sweetSpot={priceSweetSpot && t('stats.sweetSpotPrice', priceSweetSpot)}
                rows={priceRows}
                dataKey="priceBucket"
                delay={100}
              />
              <VelocityChartCard
                icon={<Gauge className="w-5 h-5 text-primary shrink-0" />}
                title={t('analyticsDetail.velocityByMileage')}
                info={t('analyticsDetail.velocityByMileageInfo')}
                description={t('analyticsDetail.velocityByMileageDesc')}
                sweetSpot={mileageSweetSpot && t('stats.sweetSpotMileage', mileageSweetSpot)}
                rows={mileageRows}
                dataKey="mileageRange"
                delay={200}
              />
            </div>

            {/* Sold Units Trend */}
            <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '300ms' }}>
              <div className="mb-4 sm:mb-5">
                <div className="flex items-center gap-2">
                  <Calendar className="w-5 h-5 text-primary shrink-0" />
                  <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.soldUnitsTrend')}</h2>
                  <InfoTooltip content={t('analyticsDetail.soldUnitsTrendInfo')} />
                  <TrendBadge dir={trendDir} />
                </div>
                <p className="text-xs text-muted-foreground mt-1 ml-7">{t('analyticsDetail.soldUnitsTrendDesc')}</p>
                {hasPartialWeek && (
                  <p className="text-xs text-muted-foreground mt-1 ml-7 italic">{t('analyticsDetail.partialWeek')}</p>
                )}
              </div>
              <ResponsiveContainer width="100%" height={260}>
                <AreaChart data={trendRows} margin={{ top: 4, right: 8, left: 0, bottom: 0 }}>
                  <defs>
                    <linearGradient id="soldUnitsFill" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="hsl(var(--primary))" stopOpacity={0.3} />
                      <stop offset="95%" stopColor="hsl(var(--primary))" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" />
                  <XAxis
                    dataKey="weekStart"
                    tick={AXIS_TICK}
                    tickFormatter={(v: string) => formatShortDate(v)}
                    interval="preserveStartEnd"
                    minTickGap={16}
                  />
                  <YAxis
                    tick={AXIS_TICK}
                    width={44}
                    allowDecimals={false}
                    label={{ value: t('analyticsDetail.axisSoldPerWeek'), angle: -90, position: 'insideLeft', fill: 'hsl(var(--muted-foreground))', fontSize: 11, dx: 4, style: { textAnchor: 'middle' } }}
                  />
                  <Tooltip content={<TrendTooltip />} />
                  <ReferenceLine
                    y={avgSoldUnits}
                    stroke="hsl(var(--muted-foreground))"
                    strokeDasharray="4 4"
                    label={{ value: t('analyticsDetail.avg'), position: 'insideTopRight', fill: 'hsl(var(--muted-foreground))', fontSize: 11 }}
                  />
                  <Area
                    type="monotone"
                    dataKey="complete"
                    name={t('analyticsDetail.soldUnits')}
                    stroke="hsl(var(--primary))"
                    strokeWidth={2}
                    fill="url(#soldUnitsFill)"
                    connectNulls={false}
                    dot={{ r: 3, fill: 'hsl(var(--primary))', strokeWidth: 0 }}
                    activeDot={{ r: 5, fill: 'hsl(var(--primary))', stroke: 'hsl(var(--card))', strokeWidth: 2 }}
                  />
                  {hasPartialWeek && (
                    <Area
                      type="monotone"
                      dataKey="partial"
                      name={t('analyticsDetail.soldUnits')}
                      stroke="hsl(var(--primary))"
                      strokeWidth={2}
                      strokeDasharray="5 4"
                      fill="none"
                      connectNulls={false}
                      dot={{ r: 3, fill: 'hsl(var(--card))', stroke: 'hsl(var(--primary))', strokeWidth: 1.5 }}
                      activeDot={false}
                      legendType="none"
                      tooltipType="none"
                    />
                  )}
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
