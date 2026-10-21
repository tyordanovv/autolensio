/**
 * "Пазарни сигнали", served by /api/market/signals. Built from official МВР first registrations
 * (data.egov.bg) against the liquidity of the listings we track, at model level only: the registry has no generation.
 * First registrations are imports and new cars entering the register, never sales — no copy built
 * on `usedImports12m` may say "продадени".
 */

export type MarketSignal = 'STOCK' | 'AVOID' | 'NICHE' | 'WATCH';
export type SignalConfidence = 'HIGH' | 'MEDIUM';
export type DepthTier = 'THIN' | 'NORMAL' | 'SATURATED';
export type ImportTrend = 'UP' | 'DOWN' | 'STABLE';
/** Why a model has no supply cover: see SignalExclusion on the backend. */
export type SignalExclusion = 'SCOPE_FLOOR' | 'NEW_MODEL' | 'UNMAPPED' | 'LOW_IMPORTS' | 'THIN_LISTINGS';

export interface ModelSignal {
  make: string;
  model: string;
  /** Used first registrations over the run's 12-month МВР window. */
  usedImports12m: number;
  usedImportsPrev12m: number;
  /** Market-relative change; null below the volume where it is more than noise. */
  importTrendPct: number | null;
  importTrend: ImportTrend | null;
  activeCount: number;
  sold90d: number;
  str90Pct: number | null;
  /** Kaplan–Meier P(sold within 30 days) over the tracked listings. */
  p30Pct: number | null;
  p30SePct: number | null;
  /** Days of supply at the current sales rate; null when nothing sold in 90 days. */
  mdsDays: number | null;
  stale90Pct: number | null;
  /** Live listings ÷ monthly national used imports. Null whenever `exclusion` is set. */
  supplyCoverMonths: number | null;
  depthTier: DepthTier | null;
  signal: MarketSignal | null;
  confidence: SignalConfidence | null;
  signal28dAgo: MarketSignal | null;
  exclusion: SignalExclusion | null;
  /** The ot-YYYY floor of the model's scrape, when it has one. */
  scopeFloorYear: number | null;
  coverageStart: string | null;
}

export interface SeasonalFactor {
  month: number;
  factor: number;
}

export type MixKey = 'HYBRID' | 'ELECTRIC' | 'DIESEL' | 'OVER_10_YEARS';

export interface MixTile {
  key: MixKey;
  latestPct: number;
  baselinePct: number | null;
  baselineYear: number | null;
}

export interface MarketTrends {
  /** Twelve factors, January first, or empty with too little history. */
  seasonal: SeasonalFactor[];
  seasonalYears: number;
  mix: MixTile[];
}

export interface MarketSignals {
  /** Null until the first run exists. */
  asOf: string | null;
  computedAt: string | null;
  importsFrom: string | null;
  importsTo: string | null;
  marketP30Pct: number | null;
  medianMdsDays: number | null;
  stock: ModelSignal[];
  avoid: ModelSignal[];
  niche: ModelSignal[];
  watch: ModelSignal[];
  trends: MarketTrends;
  source: string;
}

export interface MarketDepth {
  asOf: string | null;
  importsTo: string | null;
  models: ModelSignal[];
  source: string;
}
