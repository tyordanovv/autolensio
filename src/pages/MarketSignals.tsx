import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AlertTriangle, ArrowRight, BadgeCheck, CalendarClock, CircleDashed, Gem, HelpCircle, PackageCheck, PackageX, TrendingUp } from 'lucide-react';
import { Bar, BarChart, CartesianGrid, Cell, ReferenceLine, ResponsiveContainer, Tooltip as ChartTooltip, XAxis, YAxis } from 'recharts';
import DashboardLayout from '@/components/layout/DashboardLayout';
import BrandLogo from '@/components/dashboard/BrandLogo';
import { Skeleton } from '@/components/ui/skeleton';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useDashboardOverview, useMarketSignals } from '@/hooks/useDashboard';
import { formatCover, importsChangeText, importsPerMonth, modelAnalyticsPath, monthName, seasonTip } from '@/lib/marketSignals';
import { formatMake, formatMonthLong, formatNumber } from '@/lib/format';
import { cn } from '@/lib/utils';
import type { DashboardOverviewItem } from '@/types/dashboard';
import type { DepthTier, MarketSignals as MarketSignalsData, MixTile, ModelSignal } from '@/types/market';

const AXIS_TICK = { fill: 'hsl(215 20% 55%)', fontSize: 11 };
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

/** Whether a number reads as good or bad news for a dealer stocking the model; colours only the explanation. */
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

const TIER_TONE: Record<DepthTier, Tone> = { THIN: 'good', NORMAL: 'neutral', SATURATED: 'bad' };

/** A label whose meaning is one hover away: dotted underline instead of a row of question marks. */
const Term = ({ label, info }: { label: string; info: string }) => (
  <Tooltip>
    <TooltipTrigger asChild>
      <dt
        tabIndex={0}
        className="inline-block text-xs text-muted-foreground underline decoration-dotted decoration-muted-foreground/50 underline-offset-[3px] cursor-help"
      >
        {label}
      </dt>
    </TooltipTrigger>
    <TooltipContent className="max-w-64 text-xs leading-relaxed">{info}</TooltipContent>
  </Tooltip>
);

interface MetricProps {
  label: string;
  info: string;
  value: string;
  sub?: string | null;
  tone?: Tone;
}

const Metric = ({ label, info, value, sub, tone = 'neutral' }: MetricProps) => (
  <div className="min-w-0">
    <Term label={label} info={info} />
    <dd className="mt-0.5 text-base font-semibold text-foreground tabular-nums">{value}</dd>
    {sub && <dd className={cn('text-xs leading-snug', TONE_TEXT[tone])}>{sub}</dd>}
  </div>
);

/**
 * The headline number of every card: the share sold within 30 days, drawn against the all-model
 * average so "48%" means something without reading the tooltip.
 */
const SpeedBar = ({ value, market }: { value: number | null; market: number | null }) => {
  const { t } = useTranslation();
  const diff = value == null || market == null ? null : value - market;
  const tone: Tone = diff == null || Math.abs(diff) < 3 ? 'neutral' : diff > 0 ? 'good' : 'bad';
  const key = diff == null || Math.abs(diff) < 3 ? 'speedSame' : diff > 0 ? 'speedFaster' : 'speedSlower';
  return (
    <div>
      <div className="flex items-baseline justify-between gap-3">
        <Term label={t('marketSignals.speedLabel')} info={t('marketSignals.speedInfo')} />
        <dd className="text-xl font-bold text-foreground tabular-nums">{pct(value)}</dd>
      </div>
      <div className="relative mt-2 h-2 rounded-full bg-secondary" aria-hidden>
        {value != null && (
          <div className={cn('h-full rounded-full', TONE_BAR[tone])} style={{ width: `${Math.min(100, Math.max(0, value))}%` }} />
        )}
        {market != null && (
          <div className="absolute -top-1 -bottom-1 w-0.5 rounded bg-foreground/70" style={{ left: `${Math.min(100, Math.max(0, market))}%` }} />
        )}
      </div>
      {market != null && value != null && (
        <dd className={cn('mt-1.5 text-xs', TONE_TEXT[tone])}>{t(`marketSignals.${key}`, { pct: Math.round(market) })}</dd>
      )}
    </div>
  );
};

interface SignalCardProps {
  m: ModelSignal;
  marketP30: number | null;
  marketMdsDays: number | null;
  overview?: DashboardOverviewItem[];
}

/**
 * One model. Every card shows the same five numbers in the same places, whatever the group, so a
 * dealer learns the layout once and compares cards at a glance; the colour of each explanation
 * line, not the order, says which numbers put the model in its group.
 */
const SignalCard = ({ m, marketP30, marketMdsDays, overview }: SignalCardProps) => {
  const { t, i18n } = useTranslation();
  const path = modelAnalyticsPath(m.make, m.model, overview);
  const confidence = m.confidence ?? 'MEDIUM';

  const runwayTone: Tone =
    m.mdsDays == null ? 'bad'
      : marketMdsDays == null || Math.abs(m.mdsDays / marketMdsDays - 1) < 0.15 ? 'neutral'
        : m.mdsDays < marketMdsDays ? 'good' : 'bad';

  return (
    <article className="h-full rounded-xl border border-border/60 bg-background/40 p-4 sm:p-5 flex flex-col gap-4">
      <header className="flex items-start gap-3">
        <BrandLogo make={m.make} className="w-9 h-9 shrink-0" />
        <div className="min-w-0">
          <h3 className="font-semibold text-foreground leading-tight break-words">{formatMake(m.make)} {m.model}</h3>
          <Tooltip>
            <TooltipTrigger asChild>
              <span tabIndex={0} className="mt-1 inline-flex items-center gap-1 text-xs text-muted-foreground cursor-help">
                {confidence === 'HIGH'
                  ? <BadgeCheck className="w-3.5 h-3.5 text-primary" aria-hidden />
                  : <CircleDashed className="w-3.5 h-3.5" aria-hidden />}
                {t(`marketSignals.confidence${confidence}`)}
              </span>
            </TooltipTrigger>
            <TooltipContent className="max-w-64 text-xs leading-relaxed">{t(`marketSignals.confidence${confidence}Info`)}</TooltipContent>
          </Tooltip>
        </div>
      </header>

      <dl className="space-y-4">
        <SpeedBar value={m.p30Pct} market={marketP30} />
        <div className="grid grid-cols-2 gap-x-4 gap-y-3 border-t border-border/60 pt-4">
          <Metric
            label={t('marketSignals.listingsLabel')}
            info={t('marketSignals.listingsInfo')}
            value={formatNumber(m.activeCount)}
            sub={m.supplyCoverMonths == null ? null : t('marketSignals.coverSub', { n: formatCover(m.supplyCoverMonths, i18n.language) })}
            tone={m.depthTier ? TIER_TONE[m.depthTier] : 'neutral'}
          />
          <Metric
            label={t('marketSignals.runwayLabel')}
            info={t('marketSignals.runwayInfo')}
            value={m.mdsDays == null ? '—' : t('marketSignals.runwayValue', { days: formatNumber(m.mdsDays) })}
            sub={m.mdsDays == null
              ? t('marketSignals.runwayNoSales')
              : marketMdsDays == null ? null : t('marketSignals.runwayMarket', { days: formatNumber(marketMdsDays) })}
            tone={runwayTone}
          />
          <Metric
            label={t('marketSignals.importsLabel')}
            info={t('marketSignals.importsInfo')}
            value={t('marketSignals.importsValue', { n: formatNumber(importsPerMonth(m.usedImports12m)) })}
            sub={importsChangeText(t, m)}
          />
          <Metric
            label={t('marketSignals.staleLabel')}
            info={t('marketSignals.staleInfo')}
            value={pct(m.stale90Pct)}
          />
        </div>
      </dl>

      {path && (
        <Link
          to={path}
          className="mt-auto inline-flex items-center gap-1 self-start text-sm font-medium text-primary hover:underline"
        >
          {t('marketSignals.openModel')} <ArrowRight className="w-3.5 h-3.5" aria-hidden />
        </Link>
      )}
    </article>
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
    <section className="card-glass p-4 sm:p-6 space-y-4 animate-fade-in">
      <div>
        <div className="flex items-center gap-2">
          {icon}
          <h2 className="text-lg font-semibold text-foreground">{title}</h2>
          <span className="text-sm text-muted-foreground">({models.length})</span>
        </div>
        <p className="text-sm text-muted-foreground mt-1">{description}</p>
      </div>
      {models.length === 0 ? (
        <p className="text-sm text-muted-foreground">{t('marketSignals.emptyList')}</p>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-3 sm:gap-4">
          {models.map(m => (
            <SignalCard
              key={`${m.make}|${m.model}`}
              m={m}
              marketP30={data.marketP30Pct}
              marketMdsDays={data.medianMdsDays}
              overview={overview}
            />
          ))}
        </div>
      )}
    </section>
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
          <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" vertical={false} />
          <XAxis dataKey="month" tick={AXIS_TICK} interval={0} />
          <YAxis tick={AXIS_TICK} tickFormatter={v => `${v > 0 ? '+' : ''}${v}%`} width={48} />
          <ReferenceLine y={0} stroke="hsl(215 20% 55%)" />
          <ChartTooltip
            cursor={{ fill: 'hsl(215 20% 55% / 0.08)' }}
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
 * named car models and must never read as advice.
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
        <div className="max-w-7xl mx-auto space-y-6">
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

          <div role="note" className="flex gap-3 rounded-xl border border-yellow-500/40 bg-yellow-500/10 p-4">
            <AlertTriangle className="w-5 h-5 text-yellow-600 dark:text-yellow-400 shrink-0 mt-0.5" aria-hidden />
            <div className="text-sm">
              <p className="font-semibold text-foreground">{t('marketSignals.disclaimerTitle')}</p>
              <p className="text-muted-foreground mt-1 leading-relaxed">{t('marketSignals.disclaimer')}</p>
            </div>
          </div>

          {error && <p className="text-destructive">{t('marketSignals.failedToLoad')}</p>}

          {isLoading && (
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
              {[0, 1].map(i => <Skeleton key={i} className="h-72 w-full" />)}
            </div>
          )}

          {data && !data.asOf && (
            <div className="card-glass p-8 text-center text-muted-foreground">{t('marketSignals.noRun')}</div>
          )}

          {data?.asOf && (
            <>
              {tipText && (
                <div className="card-glass p-4 flex gap-3 items-start animate-fade-in">
                  <CalendarClock className="w-5 h-5 text-primary shrink-0 mt-0.5" aria-hidden />
                  <p className="text-sm text-foreground">
                    <span className="font-semibold">{t('marketSignals.seasonLabel')}.</span> {tipText}
                  </p>
                </div>
              )}

              <div className="space-y-4 sm:space-y-6">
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
                  icon={<Gem className="w-5 h-5 text-sky-500" aria-hidden />}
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
