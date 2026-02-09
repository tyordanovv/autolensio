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
  endYear: number | null;
}

export type CarGenerationsResponse = Record<string, Record<string, CarGenerationDto[]>>;

export interface FuelGearboxStat {
  fuelType: string;
  gearbox: string;
  listingsCount: number;
  avgPrice: number;
  avgDaysOnMarket: number;
}

export interface VelocityByPrice {
  priceBucket: string;
  soldUnits: number;
  avgDaysToSell: number;
}

export interface VelocityByMileage {
  mileageRange: string;
  soldUnits: number;
  avgDaysToSell: number;
}

export interface SoldUnitsTrend {
  date: string;
  soldUnits: number;
}

export interface CarDetailResponse {
  make: string;
  model: string;
  computedGeneration: string;
  startYear: number;
  endYear: number | null;
  fuelGearboxStats: FuelGearboxStat[];
  velocityByPrice: VelocityByPrice[];
  velocityByMileage: VelocityByMileage[];
  soldUnitsTrend: SoldUnitsTrend[];
}
