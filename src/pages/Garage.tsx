import { useState, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import DashboardLayout from '@/components/layout/DashboardLayout';
import { useDealerCars, useCreateDealerCar, useUpdateDealerCar, useCarGenerations } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { DealerCarResponse, SaveDealerCarRequest } from '@/services/dashboardApi';
import { CarGenerationDto } from '@/types/dashboard';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogFooter,
} from '@/components/ui/dialog';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Checkbox } from '@/components/ui/checkbox';
import { Car, Plus, Pencil, CalendarDays, Gauge, Fuel, Euro, TrendingDown } from 'lucide-react';
import { toast } from 'sonner';
import { AutoStartTour } from '@/contexts/OnboardingContext';

const FUEL_TYPES = ['petrol', 'diesel', 'lpg', 'electric', 'hybrid'];
const GEARBOX_TYPES: { value: string; tKey: string }[] = [
  { value: 'manual', tKey: 'gearbox.manual' },
  { value: 'automatic', tKey: 'gearbox.automatic' },
  { value: 'semi-automatic', tKey: 'gearbox.semiAutomatic' },
];
const STATUS_OPTIONS = ['WAITING', 'PUBLISHED', 'PREPAID', 'SOLD'] as const;
type DealerCarStatus = typeof STATUS_OPTIONS[number];

const STATUS_META: Record<DealerCarStatus, { tKey: string; color: string }> = {
  WAITING:   { tKey: 'garage.statusWaiting',  color: 'bg-blue-500/10 text-blue-600 dark:text-blue-400 border-blue-500/20' },
  PUBLISHED: { tKey: 'garage.statusPublished', color: 'bg-primary/10 text-primary border-primary/20' },
  PREPAID:   { tKey: 'garage.statusPrepaid',   color: 'bg-purple-500/10 text-purple-600 dark:text-purple-400 border-purple-500/20' },
  SOLD:      { tKey: 'garage.statusSold',      color: 'bg-green-500/10 text-green-600 dark:text-green-400 border-green-500/20' },
};

// Selectable statuses based on the SAVED (persisted) status of the car.
// While the dialog is open the user can freely pick any allowed value —
// restrictions only reflect what is already in the DB.
// SOLD is terminal; PUBLISHED is backend-only, treated the same as WAITING.
const STATUS_TRANSITIONS: Record<string, DealerCarStatus[]> = {
  WAITING:   ['WAITING', 'PREPAID', 'SOLD'],
  PUBLISHED: ['WAITING', 'PREPAID', 'SOLD'],
  PREPAID:   ['PREPAID', 'SOLD'],
  SOLD:      [],
};
const TODAY = new Date().toISOString().slice(0, 10);

const toDateInputValue = (iso: string | null | undefined): string => {
  if (!iso) return '';
  return iso.slice(0, 10);
};

const toInstant = (dateStr: string): string | undefined => {
  if (!dateStr) return undefined;
  return new Date(dateStr).toISOString();
};

interface CarFormState {
  make: string;
  model: string;
  generation: string;
  year: string;
  km: string;
  ps: string;
  fuelType: string;
  gearbox: string;
  engineSize: string;
  color: string;
  awd: boolean;
  price: string;
  status: string;
  publishedAt: string;
  soldAt: string;
}

const emptyForm = (): CarFormState => ({
  make: '',
  model: '',
  generation: '',
  year: '',
  km: '',
  ps: '',
  fuelType: '',
  gearbox: '',
  engineSize: '',
  color: '',
  awd: false,
  price: '',
  status: 'WAITING',
  publishedAt: '',
  soldAt: '',
});

const carToForm = (car: DealerCarResponse): CarFormState => ({
  make: car.make,
  model: car.model,
  generation: car.generation ?? '',
  year: String(car.year),
  km: String(car.km),
  ps: String(car.ps),
  fuelType: car.fuelType ?? '',
  gearbox: car.gearbox ?? '',
  engineSize: car.engineSize ?? '',
  color: car.color ?? '',
  awd: car.awd ?? false,
  price: String(car.price),
  status: car.status ?? 'sold',
  publishedAt: toDateInputValue(car.publishedAt),
  soldAt: toDateInputValue(car.soldAt),
});

const formToRequest = (f: CarFormState): SaveDealerCarRequest => ({
  make: f.make,
  model: f.model,
  generation: f.generation || undefined,
  year: parseInt(f.year, 10),
  km: parseInt(f.km, 10),
  ps: parseInt(f.ps, 10),
  fuelType: f.fuelType || undefined,
  gearbox: f.gearbox || undefined,
  engineSize: f.engineSize || undefined,
  color: f.color || undefined,
  awd: f.awd || undefined,
  price: parseInt(f.price, 10),
  status: f.status || undefined,
  publishedAt: toInstant(f.publishedAt),
  soldAt: toInstant(f.soldAt),
});

/* ── Shared sub-components ── */

interface FormFieldProps {
  label: string;
  required?: boolean;
  children: React.ReactNode;
}
const FormField = ({ label, required, children }: FormFieldProps) => (
  <div className="space-y-1.5">
    <Label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">
      {label}{required && <span className="text-primary ml-0.5">*</span>}
    </Label>
    {children}
  </div>
);

const StatCard = ({ icon: Icon, label, value, color }: {
  icon: React.ElementType; label: string; value: string; color: string;
}) => (
  <div className="card-glass p-4 flex items-center gap-3">
    <div className={`w-9 h-9 rounded-lg flex items-center justify-center flex-shrink-0 ${color}`}>
      <Icon className="h-4 w-4" />
    </div>
    <div className="min-w-0">
      <p className="text-xs text-muted-foreground truncate">{label}</p>
      <p className="text-lg font-bold text-foreground leading-tight">{value}</p>
    </div>
  </div>
);

const CarCardSkeleton = () => (
  <div className="card-glass p-4 space-y-3">
    <div className="flex justify-between">
      <Skeleton className="h-5 w-32" />
      <Skeleton className="h-5 w-16 rounded-full" />
    </div>
    <Skeleton className="h-4 w-24" />
    <div className="flex gap-3 pt-1">
      <Skeleton className="h-4 w-20" />
      <Skeleton className="h-4 w-20" />
    </div>
    <div className="flex justify-between pt-2">
      <Skeleton className="h-6 w-24" />
      <Skeleton className="h-8 w-8 rounded" />
    </div>
  </div>
);

/* ── Garage page ── */

const Garage = () => {
  const { t, i18n } = useTranslation();
  const { data: cars, isLoading, error } = useDealerCars();
  const { data: generations } = useCarGenerations();
  const createMutation = useCreateDealerCar();
  const updateMutation = useUpdateDealerCar();

  const [dialogOpen, setDialogOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<DealerCarResponse | null>(null);
  const [form, setForm] = useState<CarFormState>(emptyForm());

  /* cascading dropdown data */
  const makes = useMemo(() => (generations ? Object.keys(generations).sort() : []), [generations]);

  const models = useMemo(() => {
    if (!generations || !form.make) return [];
    return Object.keys(generations[form.make] ?? {}).sort();
  }, [generations, form.make]);

  const genDtos = useMemo((): CarGenerationDto[] => {
    if (!generations || !form.make || !form.model) return [];
    return generations[form.make]?.[form.model] ?? [];
  }, [generations, form.make, form.model]);

  const selectedGenDto = useMemo(() =>
    genDtos.find(g => g.generation === form.generation) ?? null,
  [genDtos, form.generation]);

  const yearOptions = useMemo((): number[] => {
    if (!selectedGenDto) return [];
    const end = selectedGenDto.endYear ?? new Date().getFullYear();
    const years: number[] = [];
    for (let y = end; y >= selectedGenDto.startYear; y--) years.push(y);
    return years;
  }, [selectedGenDto]);

  /* stats */
  const stats = useMemo(() => {
    const total = cars?.length ?? 0;
    const sold = cars?.filter(c => c.status === 'SOLD').length ?? 0;
    const withDays = cars?.filter(c => c.daysOnMarket != null) ?? [];
    const avgDays = withDays.length
      ? Math.round(withDays.reduce((s, c) => s + (c.daysOnMarket ?? 0), 0) / withDays.length)
      : 0;
    return { total, sold, avgDays };
  }, [cars]);

  /* form handlers */
  const openAdd = () => { setEditTarget(null); setForm(emptyForm()); setDialogOpen(true); };
  const openEdit = (car: DealerCarResponse) => { setEditTarget(car); setForm(carToForm(car)); setDialogOpen(true); };

  const set = (field: keyof CarFormState) => (value: string | boolean) =>
    setForm(prev => ({ ...prev, [field]: value }));

  const handleMakeChange = (value: string) =>
    setForm(prev => ({ ...prev, make: value, model: '', generation: '', year: '' }));

  const handleModelChange = (value: string) =>
    setForm(prev => ({ ...prev, model: value, generation: '', year: '' }));

  const handleGenerationChange = (value: string) =>
    setForm(prev => ({ ...prev, generation: value, year: '' }));

  const handleStatusChange = (value: string) =>
    setForm(prev => ({
      ...prev,
      status: value,
      soldAt: value === 'SOLD' ? (prev.soldAt || TODAY) : '',
    }));

  const handleSubmit = async () => {
    const yearNum = parseInt(form.year, 10);
    const kmNum = parseInt(form.km, 10);
    const psNum = parseInt(form.ps, 10);
    const priceNum = parseInt(form.price, 10);

    if (!form.make)                         return toast.error(`${t('garage.make')} е задължително`);
    if (!form.model)                        return toast.error(`${t('garage.model')} е задължително`);
    if (isNaN(yearNum) || yearNum < 1900 || yearNum > 2100)  return toast.error(`${t('garage.year')}: 1900–2100`);
    if (isNaN(kmNum)   || kmNum < 0)        return toast.error(`${t('garage.km')} е невалидно`);
    if (isNaN(psNum)   || psNum < 0)        return toast.error(`${t('garage.ps')} е невалидно`);
    if (isNaN(priceNum) || priceNum < 0)    return toast.error(`${t('garage.price')} е невалидна`);

    try {
      if (editTarget) {
        await updateMutation.mutateAsync({ id: editTarget.id, data: formToRequest(form) });
        toast.success(t('garage.updatedSuccess'));
      } else {
        await createMutation.mutateAsync(formToRequest(form));
        toast.success(t('garage.savedSuccess'));
      }
      setDialogOpen(false);
    } catch (err) {
      if (isSessionExpiredError(err)) return; // already reported, user is heading to /login
      toast.error((err as Error).message || t('garage.failedToSave'));
    }
  };

  const isBusy = createMutation.isPending || updateMutation.isPending;

  const fmt = (iso: string | null | undefined) => {
    if (!iso) return null;
    return new Date(iso).toLocaleDateString(i18n.language === 'bg' ? 'bg-BG' : 'en-US', {
      year: 'numeric', month: 'short', day: 'numeric',
    });
  };

  if (error) {
    return (
      <DashboardLayout>
        <div className="flex items-center justify-center h-[50vh]">
          <p className="text-destructive text-lg">{t('garage.failedToLoad')}</p>
        </div>
      </DashboardLayout>
    );
  }

  return (
    <DashboardLayout>
      <AutoStartTour tourId="garage" ready={!isLoading} />
      <div className="space-y-6 max-w-7xl mx-auto animate-fade-in">

        <div className="flex items-start justify-between gap-4">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('garage.title')}</h1>
            <p className="text-muted-foreground mt-1 text-sm">{t('garage.subtitle')}</p>
          </div>
          <Button data-tour="garage-add-button" onClick={openAdd} className="gap-2 flex-shrink-0">
            <Plus className="h-4 w-4" />
            <span className="hidden sm:inline">{t('garage.addCar')}</span>
            <span className="sm:hidden">+</span>
          </Button>
        </div>

        <div data-tour="garage-cars" className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-4">
          <StatCard icon={Car}          label={t('garage.title')}        value={isLoading ? '—' : String(stats.total)}                              color="bg-primary/10 text-primary" />
          <StatCard icon={TrendingDown} label={t('garage.statusSold')}   value={isLoading ? '—' : String(stats.sold)}                              color="bg-green-500/10 text-green-500" />
          <StatCard icon={CalendarDays} label={t('garage.daysOnMarket')} value={isLoading ? '—' : stats.avgDays > 0 ? `${stats.avgDays}д` : '—'}  color="bg-yellow-500/10 text-yellow-500" />
        </div>

        {isLoading ? (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[0, 1, 2, 3, 4, 5].map(i => <CarCardSkeleton key={i} />)}
          </div>
        ) : !cars || cars.length === 0 ? (
          <div className="card-glass flex flex-col items-center justify-center py-24 text-center gap-5">
            <div className="w-16 h-16 rounded-2xl bg-primary/10 flex items-center justify-center">
              <Car className="h-8 w-8 text-primary/60" />
            </div>
            <div>
              <p className="text-base font-semibold text-foreground">{t('garage.noGarage')}</p>
              <p className="text-sm text-muted-foreground mt-1">{t('garage.noGarageDesc')}</p>
            </div>
            <Button onClick={openAdd} className="gap-2">
              <Plus className="h-4 w-4" />
              {t('garage.addCar')}
            </Button>
          </div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {cars.map((car, i) => (
              <CarCard key={car.id} car={car} index={i} onEdit={openEdit} fmt={fmt} t={t} />
            ))}
          </div>
        )}
      </div>

      <CarFormDialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        editTarget={editTarget}
        form={form}
        makes={makes}
        models={models}
        genDtos={genDtos}
        yearOptions={yearOptions}
        set={set}
        handleMakeChange={handleMakeChange}
        handleModelChange={handleModelChange}
        handleGenerationChange={handleGenerationChange}
        handleStatusChange={handleStatusChange}
        handleSubmit={handleSubmit}
        isBusy={isBusy}
        t={t}
      />
    </DashboardLayout>
  );
};

/* ── Car Card ── */
interface CarCardProps {
  car: DealerCarResponse;
  index: number;
  onEdit: (car: DealerCarResponse) => void;
  fmt: (iso: string | null | undefined) => string | null;
  t: (key: string) => string;
}

const CarCard = ({ car, index, onEdit, fmt, t }: CarCardProps) => {
  const isSold = car.status === 'SOLD';
  const statusKey = (car.status ?? 'WAITING') as DealerCarStatus;
  const meta = STATUS_META[statusKey] ?? STATUS_META.WAITING;

  const gearboxLabel = (val: string | null) => {
    if (!val) return null;
    const map: Record<string, string> = {
      manual: t('gearbox.manual'),
      automatic: t('gearbox.automatic'),
      'semi-automatic': t('gearbox.semiAutomatic'),
    };
    return map[val] ?? val;
  };

  return (
    <div
      className="card-glass p-5 flex flex-col gap-4 animate-fade-in group"
      style={{ animationDelay: `${index * 60}ms` }}
    >
      <div className="flex items-start justify-between gap-2">
        <div className="min-w-0">
          <p className="text-base font-bold text-foreground leading-tight truncate">
            {car.make.charAt(0).toUpperCase() + car.make.slice(1)} {car.model}
          </p>
          {car.generation && (
            <p className="text-xs text-muted-foreground mt-0.5 truncate">{car.generation}</p>
          )}
        </div>
        <span className={`flex-shrink-0 inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold border ${meta.color}`}>
          {t(meta.tKey)}
        </span>
      </div>

      <div className="flex items-center gap-2 flex-wrap">
        <span className="px-2 py-0.5 rounded bg-muted text-muted-foreground text-xs font-medium">{car.year}</span>
        {car.fuelType && (
          <span className="flex items-center gap-1 text-xs text-muted-foreground">
            <Fuel className="h-3 w-3" />
            {t(`fuel.${car.fuelType}`)}
          </span>
        )}
        {car.gearbox && (
          <span className="text-xs text-muted-foreground">{gearboxLabel(car.gearbox)}</span>
        )}
      </div>

      <div className="grid grid-cols-2 gap-2">
        <div className="flex items-center gap-1.5 text-sm">
          <Gauge className="h-3.5 w-3.5 text-muted-foreground flex-shrink-0" />
          <span className="text-foreground font-medium">{car.km.toLocaleString()}</span>
          <span className="text-muted-foreground text-xs">km</span>
        </div>
        <div className="flex items-center gap-1.5 text-sm">
          <span className="text-foreground font-medium">{car.ps}</span>
          <span className="text-muted-foreground text-xs">PS</span>
          {car.awd && <span className="text-xs text-primary font-medium">AWD</span>}
        </div>
      </div>

      <div className="border-t border-border" />

      <div className="flex items-center justify-between">
        <div>
          <div className="flex items-center gap-1 text-foreground">
            <Euro className="h-4 w-4 text-muted-foreground" />
            <span className="text-xl font-bold">{car.price.toLocaleString()}</span>
          </div>
          {car.daysOnMarket != null && (
            <p className="text-xs text-muted-foreground flex items-center gap-1 mt-0.5">
              <CalendarDays className="h-3 w-3" />
              {car.daysOnMarket} {t('garage.daysOnMarket').toLowerCase()}
            </p>
          )}
          {isSold && car.soldAt && (
            <p className="text-xs text-muted-foreground mt-0.5">{fmt(car.soldAt)}</p>
          )}
        </div>
        <Button
          size="sm"
          variant="outline"
          onClick={() => onEdit(car)}
          className="opacity-0 group-hover:opacity-100 transition-opacity h-8 w-8 p-0"
        >
          <Pencil className="h-3.5 w-3.5" />
        </Button>
      </div>
    </div>
  );
};

/* ── Form Dialog ── */
interface CarFormDialogProps {
  open: boolean;
  onClose: () => void;
  editTarget: DealerCarResponse | null;
  form: CarFormState;
  makes: string[];
  models: string[];
  genDtos: CarGenerationDto[];
  yearOptions: number[];
  set: (field: keyof CarFormState) => (value: string | boolean) => void;
  handleMakeChange: (value: string) => void;
  handleModelChange: (value: string) => void;
  handleGenerationChange: (value: string) => void;
  handleStatusChange: (value: string) => void;
  handleSubmit: () => void;
  isBusy: boolean;
  t: (key: string) => string;
}

const CarFormDialog = ({
  open, onClose, editTarget, form, makes, models, genDtos, yearOptions,
  set, handleMakeChange, handleModelChange, handleGenerationChange,
  handleStatusChange, handleSubmit, isBusy, t,
}: CarFormDialogProps) => (
  <Dialog open={open} onOpenChange={o => !o && onClose()}>
    <DialogContent className="max-w-2xl max-h-[92vh] overflow-y-auto">
      <DialogHeader>
        <DialogTitle className="text-lg font-bold">
          {editTarget ? t('garage.editCarTitle') : t('garage.addCarTitle')}
        </DialogTitle>
      </DialogHeader>

      <div className="space-y-5 py-1">

        {/* Vehicle */}
        <section className="space-y-3">
          <p className="text-xs font-semibold text-muted-foreground uppercase tracking-widest">{t('garage.sectionVehicle')}</p>
          <div className="grid grid-cols-2 gap-3">

            <FormField label={t('garage.make')} required>
              {makes.length > 0 ? (
                <Select value={form.make} onValueChange={handleMakeChange}>
                  <SelectTrigger><SelectValue placeholder={t('carPicker.makePlaceholder')} /></SelectTrigger>
                  <SelectContent>{makes.map(m => <SelectItem key={m} value={m}>{m.charAt(0).toUpperCase() + m.slice(1)}</SelectItem>)}</SelectContent>
                </Select>
              ) : (
                <Input value={form.make} onChange={e => set('make')(e.target.value)} placeholder="BMW" />
              )}
            </FormField>

            <FormField label={t('garage.model')} required>
              {models.length > 0 ? (
                <Select value={form.model} onValueChange={handleModelChange} disabled={!form.make}>
                  <SelectTrigger><SelectValue placeholder={t('carPicker.modelPlaceholder')} /></SelectTrigger>
                  <SelectContent>{models.map(m => <SelectItem key={m} value={m}>{m}</SelectItem>)}</SelectContent>
                </Select>
              ) : (
                <Input value={form.model} onChange={e => set('model')(e.target.value)} placeholder="3 Series" />
              )}
            </FormField>

            <FormField label={t('garage.generation')}>
              {genDtos.length > 0 ? (
                <Select value={form.generation} onValueChange={handleGenerationChange} disabled={!form.model}>
                  <SelectTrigger><SelectValue placeholder={t('carPicker.generationPlaceholder')} /></SelectTrigger>
                  <SelectContent>
                    {genDtos.map(g => (
                      <SelectItem key={g.generation} value={g.generation}>
                        {g.generation} ({g.startYear}–{g.endYear ?? '…'})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              ) : (
                <Input value={form.generation} onChange={e => set('generation')(e.target.value)} placeholder="E90" />
              )}
            </FormField>

            <FormField label={t('garage.year')} required>
              {yearOptions.length > 0 ? (
                <Select value={form.year} onValueChange={val => set('year')(val)} disabled={!form.generation}>
                  <SelectTrigger><SelectValue placeholder={t('carPicker.generationPlaceholder')} /></SelectTrigger>
                  <SelectContent>{yearOptions.map(y => <SelectItem key={y} value={String(y)}>{y}</SelectItem>)}</SelectContent>
                </Select>
              ) : (
                <Input
                  type="number"
                  min={1900}
                  max={2100}
                  value={form.year}
                  onChange={e => set('year')(e.target.value)}
                  placeholder="2020"
                  disabled={genDtos.length > 0 && !form.generation}
                  className={genDtos.length > 0 && !form.generation ? 'opacity-40' : ''}
                />
              )}
            </FormField>

          </div>
        </section>

        {/* Specs */}
        <section className="space-y-3">
          <p className="text-xs font-semibold text-muted-foreground uppercase tracking-widest">{t('garage.sectionSpecs')}</p>
          <div className="grid grid-cols-2 gap-3">

            <FormField label={t('garage.km')} required>
              <Input type="number" min={0} value={form.km} onChange={e => set('km')(e.target.value)} placeholder="150000" />
            </FormField>

            <FormField label={t('garage.ps')} required>
              <Input type="number" min={0} value={form.ps} onChange={e => set('ps')(e.target.value)} placeholder="150" />
            </FormField>

            <FormField label={t('garage.fuelType')}>
              <Select value={form.fuelType} onValueChange={val => set('fuelType')(val)}>
                <SelectTrigger><SelectValue placeholder="—" /></SelectTrigger>
                <SelectContent>{FUEL_TYPES.map(f => <SelectItem key={f} value={f}>{t(`fuel.${f}`)}</SelectItem>)}</SelectContent>
              </Select>
            </FormField>

            <FormField label={t('garage.gearbox')}>
              <Select value={form.gearbox} onValueChange={val => set('gearbox')(val)}>
                <SelectTrigger><SelectValue placeholder="—" /></SelectTrigger>
                <SelectContent>
                  {GEARBOX_TYPES.map(g => <SelectItem key={g.value} value={g.value}>{t(g.tKey)}</SelectItem>)}
                </SelectContent>
              </Select>
            </FormField>

            <FormField label={t('garage.engineSize')}>
              <Input type="number" min={0} value={form.engineSize} onChange={e => set('engineSize')(e.target.value)} placeholder="1998" />
            </FormField>

            <FormField label={t('garage.color')}>
              <Input value={form.color} onChange={e => set('color')(e.target.value)} placeholder="Black" />
            </FormField>

            <div className="col-span-2 flex items-center gap-2.5 pt-1">
              <Checkbox id="awd" checked={form.awd} onCheckedChange={checked => set('awd')(!!checked)} />
              <Label htmlFor="awd" className="cursor-pointer text-sm">{t('garage.awd')}</Label>
            </div>

          </div>
        </section>

        {/* Sale */}
        <section className="space-y-3">
          <p className="text-xs font-semibold text-muted-foreground uppercase tracking-widest">{t('garage.sectionSale')}</p>
          <div className="grid grid-cols-2 gap-3">

            <FormField label={`${t('garage.price')} (€)`} required>
              <Input type="number" min={0} value={form.price} onChange={e => set('price')(e.target.value)} placeholder="25000" />
            </FormField>

            <FormField label={t('garage.status')}>
              {(() => {
                // Use the *saved* status to determine what's allowed, not the
                // current in-form value — so the user can freely change their
                // mind within the dialog before hitting Save.
                const savedStatus = editTarget?.status ?? 'WAITING';
                const selectable: DealerCarStatus[] = !editTarget
                  ? ['WAITING', 'PREPAID', 'SOLD']
                  : STATUS_TRANSITIONS[savedStatus] ?? [];
                const isFinal = !!editTarget && selectable.length === 0;
                return (
                  <Select value={form.status} onValueChange={handleStatusChange} disabled={isFinal}>
                    <SelectTrigger><SelectValue /></SelectTrigger>
                    <SelectContent>
                      {selectable.map(s => (
                        <SelectItem key={s} value={s}>{t(STATUS_META[s].tKey)}</SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                );
              })()}
            </FormField>

            <FormField label={t('garage.publishedAt')}>
              <Input type="date" value={form.publishedAt} onChange={e => set('publishedAt')(e.target.value)} />
            </FormField>

            <FormField label={t('garage.soldAt')}>
              <Input
                type="date"
                value={form.soldAt}
                max={TODAY}
                onChange={e => set('soldAt')(e.target.value)}
                disabled={form.status !== 'SOLD'}
                className={form.status !== 'SOLD' ? 'opacity-40' : ''}
              />
            </FormField>

          </div>
        </section>

      </div>

      <DialogFooter className="gap-2">
        <Button variant="outline" onClick={onClose} disabled={isBusy}>
          {t('garage.cancel')}
        </Button>
        <Button onClick={handleSubmit} disabled={isBusy} className="min-w-20">
          {isBusy ? t('garage.saving') : t('garage.save')}
        </Button>
      </DialogFooter>
    </DialogContent>
  </Dialog>
);

export default Garage;
