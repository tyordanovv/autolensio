import type { TFunction } from 'i18next';
import type { AnalyticsConfiguration, CarDetailFilters } from '@/services/dashboardApi';
import { formatNumber, fuelKey, gearboxKey } from '@/lib/format';

/**
 * One open end reads as "up to 300" / "from 2015", both ends as "2015–2020". The old chips
 * printed the missing end as a question mark ("? – 300 PS"), which looked like broken data.
 */
const rangeText = (t: TFunction, min: number | undefined, max: number | undefined, fmt: (n: number) => string) => {
  if (min != null && max != null) return `${fmt(min)}–${fmt(max)}`;
  if (min != null) return t('analyticsDetail.rangeFrom', { min: fmt(min) });
  if (max != null) return t('analyticsDetail.rangeTo', { max: fmt(max) });
  return null;
};

export interface FilterChip {
  key: string;
  label: string;
}

export const buildFilterChips = (filters: CarDetailFilters, t: TFunction): FilterChip[] => {
  const chips: FilterChip[] = [];
  const plain = (n: number) => String(n);
  const num = (n: number) => formatNumber(n);

  const ps = rangeText(t, filters.minPs, filters.maxPs, plain);
  if (ps) chips.push({ key: 'ps', label: `${ps} ${t('analyticsDetail.psUnit')}` });

  const year = rangeText(t, filters.minYear, filters.maxYear, plain);
  if (year) chips.push({ key: 'year', label: year });

  const km = rangeText(t, filters.minKm, filters.maxKm, num);
  if (km) chips.push({ key: 'km', label: `${km} km` });

  if (filters.fuel) chips.push({ key: 'fuel', label: t(`fuel.${fuelKey(filters.fuel)}`, { defaultValue: filters.fuel }) });
  if (filters.gearbox) chips.push({ key: 'gearbox', label: t(`gearbox.${gearboxKey(filters.gearbox)}`, { defaultValue: filters.gearbox }) });
  if (filters.allWheelDrive != null) {
    chips.push({
      key: 'awd',
      label: `${t('analyticsDetail.allWheelDriveFilter')}: ${filters.allWheelDrive ? t('common.yes') : t('common.no')}`,
    });
  }
  return chips;
};

/** Saved filters, with the API's nulls dropped so they read (and cache) the same as hand-picked ones. */
export const configToFilters = (config: AnalyticsConfiguration): CarDetailFilters => {
  const all: CarDetailFilters = {
    minPs: config.minPs,
    maxPs: config.maxPs,
    minYear: config.minYear,
    maxYear: config.maxYear,
    minKm: config.minKm,
    maxKm: config.maxKm,
    fuel: config.fuel,
    gearbox: config.gearbox,
    allWheelDrive: config.allWheelDrive,
  };
  return Object.fromEntries(Object.entries(all).filter(([, v]) => v != null)) as CarDetailFilters;
};
