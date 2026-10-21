import type { TFunction } from 'i18next';
import type { DashboardOverviewItem } from '@/types/dashboard';
import type { GarageBenchmarkResponse } from '@/services/dashboardApi';
import type { DepthTier, ModelSignal, SeasonalFactor } from '@/types/market';

/** Signals are model level; makes and models arrive in mixed catalog casing, so match lower-case. */
export const depthKey = (make: string, model: string) => `${make.trim().toLowerCase()}|${model.trim().toLowerCase()}`;

export const indexDepth = (models: ModelSignal[] | undefined): Map<string, ModelSignal> => {
  const out = new Map<string, ModelSignal>();
  (models ?? []).forEach(m => out.set(depthKey(m.make, m.model), m));
  return out;
};

/** "3,6" / "3.6" — supply cover is a month count with one decimal. */
export const formatCover = (months: number, lang?: string) =>
  months.toLocaleString(lang === 'en' ? 'en-GB' : 'bg-BG', { minimumFractionDigits: 1, maximumFractionDigits: 1 });

/** "~186" used imports a month, from the 12-month total. */
export const importsPerMonth = (usedImports12m: number) => Math.round(usedImports12m / 12);

export interface SeasonTip {
  kind: 'peak' | 'dip';
  /** 1–12 */
  month: number;
  pct: number;
}

/**
 * The next month (of the next two) that moves used imports at least 5% off the trend. Mirrors
 * MarketSignalsEmailTemplates.seasonTip so the screen and the monthly email say the same thing.
 */
export const seasonTip = (asOf: string | null, factors: SeasonalFactor[], today = new Date()): SeasonTip | null => {
  if (factors.length !== 12) return null;
  // The tip is about what comes next for the reader, so it counts from today, not from the run.
  const base = asOf && new Date(asOf) > today ? new Date(asOf) : today;
  for (let ahead = 1; ahead <= 2; ahead++) {
    const month = ((base.getMonth() + ahead) % 12) + 1;
    const f = factors[month - 1].factor;
    const pct = Math.round(Math.abs(f - 1) * 100);
    if (f >= 1.05) return { kind: 'peak', month, pct };
    if (f <= 0.95) return { kind: 'dip', month, pct };
  }
  return null;
};

/** Month name in the reader's language, for the calendar and the tip. */
export const monthName = (month: number, lang?: string, style: 'long' | 'short' = 'long') => {
  const long = new Date(2026, month - 1, 1).toLocaleDateString(lang === 'en' ? 'en-GB' : 'bg-BG', { month: 'long' });
  // bg-BG has no short month name in Intl (it prints "01"), so cut the long one.
  return style === 'long' ? long : long.slice(0, 3);
};

/**
 * Where a model-level card links to: the model's busiest generation in the dashboard overview,
 * since the analytics page is per generation. Null when the overview has none for the model.
 */
export const modelAnalyticsPath = (make: string, model: string, overview: DashboardOverviewItem[] | undefined) => {
  const key = depthKey(make, model);
  const best = (overview ?? [])
    .filter(item => depthKey(item.make, item.model) === key)
    .sort((a, b) => b.stats.activeCount + b.stats.soldCount - (a.stats.activeCount + a.stats.soldCount))[0];
  return best
    ? `/analytics/${encodeURIComponent(best.make)}/${encodeURIComponent(best.model)}/${encodeURIComponent(best.computedGeneration)}`
    : null;
};

/** Chip colours by depth tier: thin is good news for a seller, saturated a caution. */
export const TIER_STYLE: Record<DepthTier, string> = {
  THIN: 'bg-green-500/10 text-green-600 dark:text-green-400 border-green-500/30',
  NORMAL: 'bg-secondary text-muted-foreground border-border',
  SATURATED: 'bg-yellow-500/10 text-yellow-700 dark:text-yellow-400 border-yellow-500/30',
};

/**
 * A per-car line under the verdict, only where the model's supply explains what the car is doing:
 * a slow car on a saturated model is the market as much as the price, and a car moving normally on
 * a thin-supply model has no reason for an early cut. Null otherwise.
 */
export const carMarketNote = (
  t: TFunction,
  lang: string,
  depth: ModelSignal | undefined,
  benchmark: GarageBenchmarkResponse | undefined,
): string | null => {
  if (!depth?.depthTier || depth.supplyCoverMonths == null || !benchmark) return null;
  const aging = benchmark.agingVerdict;
  if (depth.depthTier === 'SATURATED' && (aging === 'SLOW' || aging === 'STUCK')) {
    return t('garageMarket.carSaturated', { months: formatCover(depth.supplyCoverMonths, lang) });
  }
  if (depth.depthTier === 'THIN' && (aging === 'FRESH' || aging === 'NORMAL')) {
    return t('garageMarket.carThin');
  }
  return null;
};
