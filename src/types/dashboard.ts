export interface SoldPerformanceView {
  make: string;
  model: string;
  computedGeneration: string;
  soldUnits: number;
  avgDaysToSell: number;
}

export interface Activity90dView {
  make: string;
  model: string;
  computedGeneration: string;
  active: number;
  soldLast90d: number;
}

export interface PriceDistributionView {
  make: string;
  model: string;
  computedGeneration: string;
  p25: number;
  median: number;
  p75: number;
}

export interface DashboardResponse {
  soldPerformanceViews: SoldPerformanceView[];
  activity90dViews: Activity90dView[];
  priceDistributionViews: PriceDistributionView[];
}

export interface CarGenerationDto {
  generation: string;
  startYear: number;
  endYear: number;
}

export type CarGenerationsResponse = Record<string, Record<string, CarGenerationDto[]>>;
