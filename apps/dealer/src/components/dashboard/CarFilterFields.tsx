import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { CarDetailFilters } from '@/services/dashboardApi';
import { useTranslation } from 'react-i18next';

const FUEL_OPTIONS = ['petrol', 'diesel', 'lpg', 'electric', 'hybrid'];
const GEARBOX_OPTIONS = ['manual', 'automatic', 'semi-automatic'];

type NumericKey = 'minPs' | 'maxPs' | 'minYear' | 'maxYear' | 'minKm' | 'maxKm';

interface CarFilterFieldsProps {
  filters: CarDetailFilters;
  onChange: (patch: Partial<CarDetailFilters>) => void;
  /** The selected generation's production years, used as the year hints instead of a made-up range. */
  yearRange?: [start: number, end: number | null];
}

const labelClass = 'text-xs font-medium text-muted-foreground uppercase tracking-wide';
const controlClass = 'h-10 text-sm bg-background/50 border-border/60 focus:border-primary';

/**
 * The optional car analytics filters, shared by the picker and the detail page. Each range is
 * one labelled from/to pair — nine loose columns read as nine unrelated fields, and the old
 * placeholders (100, 300, 2015…) looked like values that were already applied.
 */
const CarFilterFields = ({ filters, onChange, yearRange }: CarFilterFieldsProps) => {
  const { t } = useTranslation();

  const numInput = (key: NumericKey, placeholder: string, ariaLabel: string) => (
    <Input
      type="number"
      inputMode="numeric"
      aria-label={ariaLabel}
      placeholder={placeholder}
      value={filters[key] ?? ''}
      onChange={e => onChange({ [key]: e.target.value ? Number(e.target.value) : undefined })}
      className={controlClass}
    />
  );

  const range = (label: string, minKey: NumericKey, maxKey: NumericKey, minHint?: string, maxHint?: string) => (
    <div className="space-y-1.5">
      <label className={labelClass}>{label}</label>
      <div className="flex items-center gap-2">
        {numInput(minKey, minHint ?? t('analyticsDetail.from'), `${label} — ${t('analyticsDetail.from')}`)}
        <span className="text-muted-foreground text-sm" aria-hidden>–</span>
        {numInput(maxKey, maxHint ?? t('analyticsDetail.to'), `${label} — ${t('analyticsDetail.to')}`)}
      </div>
    </div>
  );

  const yearFrom = yearRange ? `${t('analyticsDetail.from')} ${yearRange[0]}` : undefined;
  const yearTo = yearRange ? `${t('analyticsDetail.to')} ${yearRange[1] ?? new Date().getFullYear()}` : undefined;

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-4">
      {range(t('analyticsDetail.powerRange'), 'minPs', 'maxPs')}
      {range(t('analyticsDetail.yearRange'), 'minYear', 'maxYear', yearFrom, yearTo)}
      {range(t('analyticsDetail.kmRange'), 'minKm', 'maxKm')}
      <div className="space-y-1.5">
        <label className={labelClass}>{t('analyticsDetail.fuelType')}</label>
        <Select value={filters.fuel ?? 'all'} onValueChange={v => onChange({ fuel: v === 'all' ? undefined : v })}>
          <SelectTrigger className={controlClass}>
            <SelectValue placeholder={t('analyticsDetail.all')} />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="all">{t('analyticsDetail.all')}</SelectItem>
            {FUEL_OPTIONS.map(f => (
              <SelectItem key={f} value={f}>{t(`fuel.${f}`)}</SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>
      <div className="space-y-1.5">
        <label className={labelClass}>{t('analyticsDetail.gearboxFilter')}</label>
        <Select value={filters.gearbox ?? 'all'} onValueChange={v => onChange({ gearbox: v === 'all' ? undefined : v })}>
          <SelectTrigger className={controlClass}>
            <SelectValue placeholder={t('analyticsDetail.all')} />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="all">{t('analyticsDetail.all')}</SelectItem>
            {GEARBOX_OPTIONS.map(g => (
              <SelectItem key={g} value={g}>{t(`gearbox.${g === 'semi-automatic' ? 'semiAutomatic' : g}`)}</SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>
      <div className="space-y-1.5">
        <label className={labelClass}>{t('analyticsDetail.allWheelDriveFilter')}</label>
        <Select
          value={filters.allWheelDrive == null ? 'all' : String(filters.allWheelDrive)}
          onValueChange={v => onChange({ allWheelDrive: v === 'all' ? undefined : v === 'true' })}
        >
          <SelectTrigger className={controlClass}>
            <SelectValue placeholder={t('analyticsDetail.all')} />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="all">{t('analyticsDetail.all')}</SelectItem>
            <SelectItem value="true">{t('common.yes')}</SelectItem>
            <SelectItem value="false">{t('common.no')}</SelectItem>
          </SelectContent>
        </Select>
      </div>
    </div>
  );
};

export default CarFilterFields;
