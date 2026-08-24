export type Confidence = 'RED' | 'AMBER' | 'GREEN';

export interface StatsBlock {
  soldCount: number;
  activeCount: number;
  dtsMedian: number | null;
  dtsP25: number | null;
  dtsP75: number | null;
  dtsConfidence: Confidence;
  priceP25: number | null;
  priceMedian: number | null;
  priceP75: number | null;
  askingMedian: number | null;
  askingGapPct: number | null;
  priceConfidence: Confidence;
  /**
   * Share of listings that are STILL UP and have been live longer than `staleAfterDays`.
   * The counterweight to the dts fields above, which only ever see cars that sold and so
   * cannot describe a car still waiting. Null below the backend's active-sample floor, and
   * null (never 0) when nothing is on the market.
   */
  staleSharePct: number | null;
  /** The window `staleSharePct` counts against, so copy can name it without hardcoding. */
  staleAfterDays: number;
}

export interface DashboardOverviewItem {
  make: string;
  model: string;
  computedGeneration: string;
  stats: StatsBlock;
  inventoryTrap: boolean;
}

export interface CarGenerationDto {
  generation: string;
  startYear: number;
  endYear: number | null;
  imageUrl?: string | null;
}

export type CarGenerationsResponse = Record<string, Record<string, CarGenerationDto[]>>;

export interface FuelGearboxStat {
  fuelType: string;
  gearbox: string;
  stats: StatsBlock;
}

export interface VelocityByPrice {
  priceBucket: string;
  soldUnits: number;
  dtsMedian: number | null;
  confidence: Confidence;
}

export interface VelocityByMileage {
  mileageRange: string;
  soldUnits: number;
  dtsMedian: number | null;
  confidence: Confidence;
}

export interface SoldUnitsWeeklyTrend {
  weekStart: string;
  soldUnits: number;
}

export interface PriceSweetSpot {
  bucket: string;
  dtsMedian: number;
  soldUnits: number;
}

export interface MileageSweetSpot {
  bucket: string;
  dtsMedian: number;
  soldUnits: number;
}

export interface CarDetailResponse {
  make: string;
  model: string;
  computedGeneration: string;
  startYear: number;
  endYear: number | null;
  stats: StatsBlock;
  priceSweetSpot: PriceSweetSpot | null;
  mileageSweetSpot: MileageSweetSpot | null;
  fuelGearboxStats: FuelGearboxStat[];
  velocityByPrice: VelocityByPrice[];
  velocityByMileage: VelocityByMileage[];
  soldUnitsWeeklyTrend: SoldUnitsWeeklyTrend[];
}
