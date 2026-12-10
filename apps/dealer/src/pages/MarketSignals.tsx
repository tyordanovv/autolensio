import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AlertTriangle, BadgeCheck, CalendarClock, ChevronRight, CircleDashed, Gem, HelpCircle, PackageCheck, PackageX, TrendingUp } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, Cell, ReferenceLine, ResponsiveContainer, Tooltip as ChartTooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '@/components/layout/DashboardLayout';
import BrandLogo from '@/components/dashboard/BrandLogo';
import { Skeleton } from '@/components/ui/skeleton';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useDashboardOverview, useMarketSignals } from '@/hooks/useDashboard';
import { TIER_STYLE, formatCover, importsChangeText, importsPerMonth, modelAnalyticsPath, monthName, seasonTip } from '@/lib/marketSignals';
import { formatMake, formatMonthLong, formatNumber } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { DashboardOverviewItem } from '@/types/dashboard';
import type { MarketSignals as MarketSignalsData, MixTile, ModelSignal, SignalConfidence } from '@/types/market';

const AXIS_TICK = { fill: 'hsl(var(--muted-foreground))', fontSize: 12 };
const UP_COLOR = 'hsl(142 71% 45%)';
const DOWN_COLOR = 'hsl(38 92% 50%)';

const Info = ({ text }: { text: string }) => (
  <Tooltip>
    <TooltipTrigger asChild>
      <button type="button" aria-label={text} className="text-muted-foreground">
        <HelpCircle className="w-3.5 h-3.5 opacity-50 hover:opacity-100 cursor-help transition-opacity" />
      </button>
    </TooltipTrigger>
    <TooltipContent className="max-w-64 text-xs leading-relaxed">{text}</TooltipContent>
  </Tooltip>
);

const pct = (v: number | null | undefined) => (v == null ? '—' : `${Math.round(v)}%`);

/** Whether the selling speed reads as good or bad news for a dealer stocking the model. */
type Tone = 'good' | 'bad' | 'neutral';

const TONE_TEXT: Record<Tone, string> = {
  good: 'text-green-600 dark:text-green-400',
  bad: 'text-yellow-700 dark:text-yellow-400',
  neutral: 'text-muted-foreground',
};

const TONE_BAR: Record<Tone, string> = {
  good: 'bg-green-500',
  bad: 'bg-yellow-500',
  neutral: 'bg-primary',
};

/**
 * One column template for the header and every row, so the numbers of all models line up and a
 * dealer compares down a column instead of hunting through cards. Below `xl` (the sidebar takes
 * 16rem of the viewport) the row stacks: model and speed first, the four figures under them, each
 * with its own label.
 */
const COLUMNS = 'xl:grid-cols-[minmax(0,1.4fr)_minmax(0,1.3fr)_minmax(0,1.3fr)_9rem_8rem_7.5rem_1rem]';

const ConfidenceIcon = ({ confidence }: { confidence: SignalConfidence }) =>
  confidence === 'HIGH'
    ? <BadgeCheck className="w-3.5 h-3.5 shrink-0 text-primary" aria-hidden />
    : <CircleDashed className="w-3.5 h-3.5 shrink-0" aria-hidden />;

/**
 * The headline number of every row: the share sold within 30 days, drawn against the all-model
 * average (the tick) so "46%" means something at a glance. This bar and the supply chip are the
 * only coloured things in a row; every other number stays neutral.
 */
const SpeedMeter = ({ value, market }: { value: number | null; market: number | null }) => {
  const { t } = useTranslation();
  const diff = value == null || market == null ? null : value - market;
  const tone: Tone = diff == null || Math.abs(diff) < 3 ? 'neutral' : diff > 0 ? 'good' : 'bad';
  const key = diff == null || Math.abs(diff) < 3 ? 'speedSame' : diff > 0 ? 'speedFaster' : 'speedSlower';
  return (
    <div>
      <div className="flex items-center gap-3">
        <span className="w-12 shrink-0 text-lg font-bold text-foreground tabular-nums">{pct(value)}</span>
        <div className="relative h-2 flex-1 rounded-full bg-secondary" aria-hidden>
          {value != null && (
            <div className={cn('h-full rounded-full', TONE_BAR[tone])} style={{ width: `${Math.min(100, Math.max(0, value))}%` }} />
          )}
          {market != null && (
            <div className="absolute -top-1 -bottom-1 w-0.5 rounded bg-foreground/70" style={{ left: `${Math.min(100, Math.max(0, market))}%` }} />
          )}
        </div>
      </div>
      {/* The table header names the market average once; the stacked layout has no header. */}
      {market != null && value != null && (
        <p className={cn('mt-1 text-xs xl:hidden', TONE_TEXT[tone])}>{t(`marketSignals.${key}`, { pct: Math.round(market) })}</p>
      )}
    </div>
  );
};

interface CellProps {
  label: string;
  numeric?: boolean;
  className?: string;
  children: React.ReactNode;
}

/** A value with its label: the label shows in the stacked layout and stays for screen readers in the table. */
const DataCell = ({ label, numeric, className, children }: CellProps) => (
  <div className={cn('min-w-0', numeric && 'xl:text-right', className)}>
    <span className="block text-xs text-muted-foreground xl:sr-only">{label}</span>
    {children}
  </div>
);

interface ColumnHeadProps {
  label: string;
  info?: string;
  sub?: string | null;
  numeric?: boolean;
}

const ColumnHead = ({ label, info, sub, numeric }: ColumnHeadProps) => (
  <div className={cn('min-w-0', numeric && 'text-right')}>
    <span className={cn('inline-flex items-center gap-1 whitespace-nowrap text-[13px] font-medium text-muted-foreground', numeric && 'justify-end')}>
      {label}
      {info && <Info text={info} />}
    </span>
    {sub && <span className="block text-xs text-muted-foreground">{sub}</span>}
  </div>
);

const SignalTableHead = ({ data }: { data: MarketSignalsData }) => {
  const { t } = useTranslation();
  return (
    <div className={cn('hidden xl:grid items-end gap-x-4 border-y border-border/60 bg-muted/40 px-5 py-2.5', COLUMNS)}>
      <ColumnHead label={t('marketSignals.modelLabel')} />
      <ColumnHead
        label={t('marketSignals.speedLabel')}
        info={t('marketSignals.speedInfo')}
        sub={data.marketP30Pct == null ? null : t('marketSignals.marketAverage', { pct: Math.round(data.marketP30Pct) })}
      />
      <ColumnHead label={t('marketSignals.supplyLabel')} info={t('marketSignals.listingsInfo')} />
      <ColumnHead
        numeric
        label={t('marketSignals.runwayLabel')}
        info={t('marketSignals.runwayInfo')}
        sub={data.medianMdsDays == null ? null : t('marketSignals.runwayMarket', { days: formatNumber(data.medianMdsDays) })}
      />
      <ColumnHead numeric label={t('marketSignals.staleLabel')} info={t('marketSignals.staleInfo')} />
      <ColumnHead numeric label={t('marketSignals.importsLabel')} info={t('marketSignals.importsInfo')} />
      <span />
    </div>
  );
};

interface SignalRowProps {
  m: ModelSignal;
  marketP30: number | null;
  overview?: DashboardOverviewItem[];
}

/**
 * One model, one row. Every row shows the same numbers in the same columns, whatever the group,
 * and the whole row opens the model's analytics when the dashboard tracks it.
 */
const SignalRow = ({ m, marketP30, overview }: SignalRowProps) => {
  const { t, i18n } = useTranslation();
  const path = modelAnalyticsPath(m.make, m.model, overview);
  const confidence = m.confidence ?? 'MEDIUM';
  const importsChange = importsChangeText(t, m);
  const layout = cn('grid grid-cols-6 items-start gap-x-4 gap-y-3 px-4 py-4 sm:px-5 md:grid-cols-12 xl:items-center xl:py-3', COLUMNS);

  const cells = (
    <>
      <div className="col-span-6 flex min-w-0 items-center gap-3 xl:col-span-1">
        <BrandLogo make={m.make} className="w-9 h-9 shrink-0" />
        <div className="min-w-0">
          <h3 className="break-words font-semibold leading-tight text-foreground">{formatMake(m.make)} {m.model}</h3>
          <p className="mt-0.5 flex items-center gap-1 text-xs text-muted-foreground">
            <ConfidenceIcon confidence={confidence} />
            {t(`marketSignals.confidence${confidence}`)}
          </p>
        </div>
      </div>

      <DataCell label={t('marketSignals.speedLabel')} className="col-span-6 xl:col-span-1">
        <SpeedMeter value={m.p30Pct} market={marketP30} />
      </DataCell>

      <DataCell label={t('marketSignals.supplyLabel')} className="col-span-6 md:col-span-3 xl:col-span-1">
        {m.depthTier && (
          <span className={cn('inline-flex items-center rounded-full border px-2 py-0.5 text-xs font-medium whitespace-nowrap', TIER_STYLE[m.depthTier])}>
            {t(`marketDepth.tier${m.depthTier}`)}
          </span>
        )}
        <p className="mt-1 text-xs text-muted-foreground">
          {m.supplyCoverMonths == null
            ? t('marketSignals.supplyListings', { listings: formatNumber(m.activeCount) })
            : t('marketSignals.supplyDetail', { listings: formatNumber(m.activeCount), n: formatCover(m.supplyCoverMonths, i18n.language) })}
        </p>
      </DataCell>

      <DataCell numeric label={t('marketSignals.runwayLabel')} className="col-span-2 md:col-span-3 xl:col-span-1">
        <p className="font-semibold text-foreground tabular-nums">
          {m.mdsDays == null ? '—' : t('marketSignals.runwayValue', { days: formatNumber(m.mdsDays) })}
        </p>
        {m.mdsDays == null && <p className="text-xs text-muted-foreground">{t('marketSignals.runwayNoSales')}</p>}
      </DataCell>

      <DataCell numeric label={t('marketSignals.staleLabel')} className="col-span-2 md:col-span-3 xl:col-span-1">
        <p className="font-semibold text-foreground tabular-nums">{pct(m.stale90Pct)}</p>
      </DataCell>

      <DataCell numeric label={t('marketSignals.importsLabel')} className="col-span-2 md:col-span-3 xl:col-span-1">
        <p className="font-semibold text-foreground tabular-nums">
          {t('marketSignals.importsValue', { n: formatNumber(importsPerMonth(m.usedImports12m)) })}
        </p>
        {importsChange && <p className="text-xs text-muted-foreground">{importsChange}</p>}
      </DataCell>

      {path ? <ChevronRight className="hidden w-4 h-4 text-muted-foreground xl:block" aria-hidden /> : <span className="hidden xl:block" />}
    </>
  );

  return (
    <li className="border-t border-border/60 first:border-t-0">
      {path ? (
        <Link
          to={path}
          aria-label={`${formatMake(m.make)} ${m.model}: ${t('marketSignals.openModel')}`}
          className={cn(layout, 'transition-colors hover:bg-muted/50 focus-visible:outline-none focus-visible:bg-muted/50 focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-ring')}
        >
          {cells}
        </Link>
      ) : (
        <div className={layout}>{cells}</div>
      )}
    </li>
  );
};

interface SignalSectionProps {
  title: string;
  description: string;
  icon: React.ReactNode;
  models: ModelSignal[];
  data: MarketSignalsData;
  overview?: DashboardOverviewItem[];
  hideWhenEmpty?: boolean;
}

const SignalSection = ({ title, description, icon, models, data, overview, hideWhenEmpty }: SignalSectionProps) => {
  const { t } = useTranslation();
  if (hideWhenEmpty && models.length === 0) return null;
  return (
    <section className="card-glass overflow-hidden animate-fade-in">
      <div className="flex flex-col gap-1 px-4 py-4 sm:px-5 lg:flex-row lg:items-baseline lg:justify-between lg:gap-8">
        <div className="flex shrink-0 items-center gap-2">
          {icon}
          <h2 className="text-lg font-semibold text-foreground">{title}</h2>
          <span className="rounded-full bg-secondary px-2 py-0.5 text-xs font-medium text-muted-foreground tabular-nums">{models.length}</span>
        </div>
        <p className="text-sm text-muted-foreground lg:text-right">{description}</p>
      </div>
      {models.length === 0 ? (
        <p className="border-t border-border/60 px-4 py-4 text-sm text-muted-foreground sm:px-5">{t('marketSignals.emptyList')}</p>
      ) : (
        <>
          <SignalTableHead data={data} />
          <ul className="border-t border-border/60 xl:border-t-0">
            {models.map(m => (
              <SignalRow key={`${m.make}|${m.model}`} m={m} marketP30={data.marketP30Pct} overview={overview} />
            ))}
          </ul>
        </>
      )}
    </section>
  );
};

/** What the two confidence marks in the rows mean, said once instead of in a tooltip on every row. */
const ConfidenceLegend = () => {
  const { t } = useTranslation();
  return (
    <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground">
      <span>{t('marketSignals.confidenceLegend')}</span>
      {(['HIGH', 'MEDIUM'] as const).map(confidence => (
        <span key={confidence} className="inline-flex items-center gap-1">
          <ConfidenceIcon confidence={confidence} />
          {t(`marketSignals.confidence${confidence}`)}
          <Info text={t(`marketSignals.confidence${confidence}Info`)} />
        </span>
      ))}
    </div>
  );
};

const SeasonCalendar = ({ data }: { data: MarketSignalsData }) => {
  const { t, i18n } = useTranslation();
  const now = new Date().getMonth() + 1;
  const rows = data.trends.seasonal.map(f => ({
    month: monthName(f.month, i18n.language, 'short'),
    deviation: Math.round((f.factor - 1) * 100),
    current: f.month === now,
  }));
  return (
    <div className="card-glass p-4 sm:p-6">
      <div className="flex items-center gap-2 mb-1">
        <CalendarClock className="w-5 h-5 text-primary" aria-hidden />
        <h3 className="text-base font-semibold text-foreground">{t('marketSignals.calendarTitle')}</h3>
        <Info text={t('marketSignals.calendarInfo', { years: data.trends.seasonalYears })} />
      </div>
      <ResponsiveContainer width="100%" height={220}>
        <BarChart data={rows} margin={{ top: 12, right: 8, left: -12, bottom: 0 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="hsl(var(--border))" vertical={false} />
          <XAxis dataKey="month" tick={AXIS_TICK} interval={0} />
          <YAxis tick={AXIS_TICK} tickFormatter={v => `${v > 0 ? '+' : ''}${v}%`} width={48} />
          <ReferenceLine y={0} stroke="hsl(var(--muted-foreground))" />
          <ChartTooltip
            cursor={{ fill: 'hsl(var(--muted-foreground) / 0.08)' }}
            formatter={(v: number) => [`${v > 0 ? '+' : ''}${v}%`, t('marketSignals.calendarAverage')]}
          />
          <Bar dataKey="deviation" radius={[3, 3, 3, 3]}>
            {rows.map(r => (
              <Cell
                key={r.month}
                fill={r.deviation >= 0 ? UP_COLOR : DOWN_COLOR}
                fillOpacity={r.current ? 1 : 0.55}
                stroke={r.current ? 'hsl(var(--foreground))' : undefined}
              />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
};

const MixTileCard = ({ tile }: { tile: MixTile }) => {
  const { t, i18n } = useTranslation();
  const num = (v: number) => v.toLocaleString(i18n.language === 'en' ? 'en-GB' : 'bg-BG', { maximumFractionDigits: 1 });
  const delta = tile.baselinePct == null ? null : Math.round((tile.latestPct - tile.baselinePct) * 10) / 10;
  return (
    <div className="card-glass p-4">
      <div className="flex items-center gap-1.5">
        <p className="text-sm text-muted-foreground">{t(`marketSignals.mix${tile.key}`)}</p>
        {tile.key === 'HYBRID' && <Info text={t('marketSignals.mixHYBRIDInfo')} />}
      </div>
      <p className="text-2xl font-bold text-foreground tabular-nums mt-1">
        {num(tile.latestPct)}%
        {delta != null && delta !== 0 && (
          <span className="ml-2 text-sm font-medium text-muted-foreground">
            {delta > 0 ? '↑' : '↓'} {num(Math.abs(delta))} {t('marketSignals.pp')}
          </span>
        )}
      </p>
      <p className="text-xs text-muted-foreground mt-1">
        {t('marketSignals.mixShare')}
        {tile.baselinePct != null && tile.baselineYear != null && (
          <> · {t('marketSignals.mixBaseline', { year: tile.baselineYear, pct: num(tile.baselinePct) })}</>
        )}
      </p>
    </div>
  );
};

/**
 * "Пазарни сигнали": which models to stock and which to avoid, from the latest monthly run (МВР
 * imports against the liquidity of the listings we track), plus the national trends behind them. Model level only. The
 * disclaimer is part of the screen, not a footnote: these are automated statistical claims about
 * named car models and must never read as advice. It sits above the lists, in full, as a quiet
 * note rather than a warning banner, so the first thing a dealer reads is still the signals.
 */
const MarketSignals = () => {
  const { t, i18n } = useTranslation();
  const { data, isLoading, error } = useMarketSignals();
  const { data: overview } = useDashboardOverview();

  const tip = data ? seasonTip(data.asOf, data.trends.seasonal) : null;
  const tipText = tip
    ? tip.kind === 'peak'
      ? t('marketSignals.seasonPeak', { month: monthName(tip.month, i18n.language), pct: tip.pct })
      : t('marketSignals.seasonDip', {
          month: monthName(tip.month, i18n.language).replace(/^./, c => c.toUpperCase()),
          pct: tip.pct,
        })
    : data && data.trends.seasonal.length === 12
      ? t('marketSignals.seasonCalm')
      : null;

  return (
    <DashboardLayout>
      <TooltipProvider>
        <div className="max-w-7xl mx-auto space-y-5">
          <div className="flex flex-col sm:flex-row sm:items-end sm:justify-between gap-2 animate-fade-in">
            <div>
              <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('marketSignals.title')}</h1>
              <p className="text-muted-foreground mt-1 text-sm sm:text-base max-w-3xl">{t('marketSignals.subtitle')}</p>
            </div>
            {data?.asOf && (
              <p className="text-xs text-muted-foreground sm:text-right shrink-0">
                {t('marketSignals.updated', {
                  date: new Date(data.asOf).toLocaleDateString(i18n.language === 'en' ? 'en-GB' : 'bg-BG', {
                    day: 'numeric', month: 'long', year: 'numeric',
                  }),
                })}
                {data.importsTo && <> · {t('marketSignals.importsThrough', { month: formatMonthLong(data.importsTo, i18n.language) })}</>}
              </p>
            )}
          </div>

          <div role="note" className="flex gap-3 rounded-lg border border-border bg-muted/40 px-4 py-3">
            <AlertTriangle className="w-4 h-4 text-yellow-600 dark:text-yellow-400 shrink-0 mt-0.5" aria-hidden />
            <p className="text-[13px] leading-relaxed text-muted-foreground">
              <span className="font-semibold text-foreground">{t('marketSignals.disclaimerTitle')}.</span>{' '}
              {t('marketSignals.disclaimer')}
            </p>
          </div>

          {error && <p className="text-destructive">{t('marketSignals.failedToLoad')}</p>}

          {isLoading && (
            <div className="space-y-4">
              {[0, 1].map(i => <Skeleton key={i} className="h-72 w-full" />)}
            </div>
          )}

          {data && !data.asOf && (
            <div className="card-glass p-8 text-center text-muted-foreground">{t('marketSignals.noRun')}</div>
          )}

          {data?.asOf && (
            <>
              {tipText && (
                <div className="flex gap-3 rounded-lg border border-primary/30 bg-primary/5 px-4 py-3 animate-fade-in">
                  <CalendarClock className="w-4 h-4 text-primary shrink-0 mt-0.5" aria-hidden />
                  <p className="text-sm text-foreground">
                    <span className="font-semibold">{t('marketSignals.seasonLabel')}.</span> {tipText}
                  </p>
                </div>
              )}

              <ConfidenceLegend />

              <div className="space-y-4 sm:space-y-5">
                <SignalSection
                  title={t('marketSignals.stockTitle')}
                  description={t('marketSignals.stockDesc')}
                  icon={<PackageCheck className="w-5 h-5 text-green-500" aria-hidden />}
                  models={data.stock}
                  data={data}
                  overview={overview}
                />
                <SignalSection
                  title={t('marketSignals.avoidTitle')}
                  description={t('marketSignals.avoidDesc')}
                  icon={<PackageX className="w-5 h-5 text-yellow-500" aria-hidden />}
                  models={data.avoid}
                  data={data}
                  overview={overview}
                />
                <SignalSection
                  title={t('marketSignals.nicheTitle')}
                  description={t('marketSignals.nicheDesc')}
                  icon={<Gem className="w-5 h-5 text-primary" aria-hidden />}
                  models={data.niche}
                  data={data}
                  overview={overview}
                  hideWhenEmpty
                />
                <SignalSection
                  title={t('marketSignals.watchTitle')}
                  description={t('marketSignals.watchDesc')}
                  icon={<TrendingUp className="w-5 h-5 text-orange-500" aria-hidden />}
                  models={data.watch}
                  data={data}
                  overview={overview}
                  hideWhenEmpty
                />
              </div>

              {(data.trends.seasonal.length === 12 || data.trends.mix.length > 0) && (
                <section className="space-y-4 animate-fade-in">
                  <div>
                    <h2 className="text-xl font-semibold text-foreground">{t('marketSignals.trendsTitle')}</h2>
                    <p className="text-sm text-muted-foreground">{t('marketSignals.trendsSubtitle')}</p>
                  </div>
                  {data.trends.seasonal.length === 12 && <SeasonCalendar data={data} />}
                  {data.trends.mix.length > 0 && (
                    <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
                      {data.trends.mix.map(tile => <MixTileCard key={tile.key} tile={tile} />)}
                    </div>
                  )}
                </section>
              )}

              <p className="text-xs text-muted-foreground">{t('marketSignals.source')}</p>
            </>
          )}
        </div>
      </TooltipProvider>
    </DashboardLayout>
  );
};

export default MarketSignals;
