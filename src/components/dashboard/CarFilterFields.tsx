import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { CarDetailFilters } from '@/services/dashboardApi';
import { useTranslation } from 'react-i18next';

const FUEL_OPTIONS = ['petrol', 'diesel', 'lpg', 'electric', 'hybrid'];
const GEARBOX_OPTIONS = ['manual', 'automatic', 'semi-automatic'];

interface CarFilterFieldsProps {
  filters: CarDetailFilters;
  onChange: (patch: Partial<CarDetailFilters>) => void;
}

/** The nine optional car analytics filters, shared by the picker and the detail page. */
const CarFilterFields = ({ filters, onChange }: CarFilterFieldsProps) => {
  const { t } = useTranslation();

  const numField = (key: 'minPs' | 'maxPs' | 'minYear' | 'maxYear' | 'minKm' | 'maxKm', label: string, placeholder: string) => (
    <div className="space-y-1.5">
      <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{label}</label>
      <Input
        type="number"
        placeholder={placeholder}
        value={filters[key] ?? ''}
        onChange={e => onChange({ [key]: e.target.value ? Number(e.target.value) : undefined })}
        className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary"
      />
    </div>
  );

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-9 gap-3 sm:gap-4">
      {numField('minPs', t('analyticsDetail.minPs'), '100')}
      {numField('maxPs', t('analyticsDetail.maxPs'), '300')}
      {numField('minYear', t('analyticsDetail.minYear'), '2015')}
      {numField('maxYear', t('analyticsDetail.maxYear'), '2023')}
      {numField('minKm', t('analyticsDetail.minKm'), '0')}
      {numField('maxKm', t('analyticsDetail.maxKm'), '300000')}
      <div className="space-y-1.5">
        <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.fuelType')}</label>
        <Select value={filters.fuel ?? 'all'} onValueChange={v => onChange({ fuel: v === 'all' ? undefined : v })}>
          <SelectTrigger className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary">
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
        <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.gearboxFilter')}</label>
        <Select value={filters.gearbox ?? 'all'} onValueChange={v => onChange({ gearbox: v === 'all' ? undefined : v })}>
          <SelectTrigger className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary">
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
        <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.allWheelDriveFilter')}</label>
        <Select
          value={filters.allWheelDrive == null ? 'all' : String(filters.allWheelDrive)}
          onValueChange={v => onChange({ allWheelDrive: v === 'all' ? undefined : v === 'true' })}
        >
          <SelectTrigger className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary">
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
