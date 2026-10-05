import { useState, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import DashboardLayout from '@/components/layout/DashboardLayout';
import { useDealerCars, useCreateDealerCar, useUpdateDealerCar, useCarGenerations, useDealerImports, useRefreshImportedOffer, useGarageBenchmarks } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { DealerCarResponse, DealerImportedOfferResponse, GarageBenchmarkResponse, SaveDealerCarRequest } from '@/services/dashboardApi';
import { CarGenerationDto } from '@/types/dashboard';
import ImportDialog from '@/pages/garage/ImportDialog';
import ImportStatusBanner from '@/pages/garage/ImportStatusBanner';
import PurchasePriceDialog from '@/pages/garage/PurchasePriceDialog';
import MarketVerdict from '@/pages/garage/MarketVerdict';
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
import { Car, Plus, Pencil, CalendarDays, Gauge, Fuel, Euro, ExternalLink, Search, RefreshCw } from 'lucide-react';
import { toast } from 'sonner';
import { AutoStartTour } from '@/contexts/OnboardingContext';
import mobileBgIconSrc from '@/assets/mobile-bg-icon.png';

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

// Imported (mobile.bg) offers only ever carry FOR_SALE/DELISTED from the
// scraper, but the dealer thinks in the same Active/Prepaid/Sold vocabulary
// as manually-added cars — so reuse those labels and colors verbatim rather
// than inventing a parallel one.
const IMPORTED_STATUS_META: Record<'FOR_SALE' | 'DELISTED', { tKey: string; color: string }> = {
  FOR_SALE: STATUS_META.WAITING,
  DELISTED: STATUS_META.SOLD,
};

const MobileBgIcon = ({ className }: { className?: string }) => (
  <img src={mobileBgIconSrc} alt="" className={className} />
);

/* ── Unified card view-model: manual (dealer_cars) + imported (mobile.bg) ── */
interface GarageCardItem {
  id: string;
  source: 'manual' | 'imported';
  make: string;
  model: string;
  generation?: string | null;
  year: number | null;
  km: number | null;
  ps?: number | null;
  fuelType?: string | null;
  gearbox?: string | null;
  awd?: boolean | null;
  price: number | null;
  purchasePrice?: number | null;
  status: string | null;
  photoUrl?: string | null;
  daysOnMarket?: number | null;
  soldAt?: string | null;
  offerUrl?: string | null;
  editable: boolean;
  /** `${source}-${id}` — how a card finds its market verdict in the benchmarks response. */
  benchmarkKey: string;
  raw: DealerCarResponse | DealerImportedOfferResponse;
}

const benchmarkKeyOf = (benchmark: GarageBenchmarkResponse) =>
  `${benchmark.source}-${benchmark.itemId}`;

const manualCarToItem = (car: DealerCarResponse): GarageCardItem => ({
  id: `manual-${car.id}`,
  source: 'manual',
  make: car.make,
  model: car.model,
  generation: car.generation,
  year: car.year,
  km: car.km,
  ps: car.ps,
  fuelType: car.fuelType,
  gearbox: car.gearbox,
  awd: car.awd,
  price: car.price,
  purchasePrice: car.purchasePrice,
  status: car.status,
  photoUrl: null,
  daysOnMarket: car.daysOnMarket,
  soldAt: car.soldAt,
  offerUrl: null,
  editable: true,
  benchmarkKey: `MANUAL-${car.id}`,
  raw: car,
});

const importedOfferToItem = (offer: DealerImportedOfferResponse): GarageCardItem => ({
  id: `imported-${offer.id}`,
  source: 'imported',
  make: offer.make,
  model: offer.model,
  // spec now comes back from the API alongside the offer, so an imported card is no
  // longer thinner than a hand-entered one
  generation: offer.generation,
  year: offer.year,
  km: offer.km,
  ps: offer.ps,
  fuelType: offer.fuel,
  gearbox: offer.gearbox,
  awd: offer.allWheelDrive,
  price: offer.price,
  purchasePrice: offer.purchasePrice,
  status: offer.status,
  photoUrl: offer.photoUrl,
  daysOnMarket: null,
  soldAt: offer.delistedAt,
  offerUrl: offer.offerUrl,
  editable: false,
  benchmarkKey: `IMPORTED-${offer.id}`,
  raw: offer,
});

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
  purchasePrice: string;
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
  purchasePrice: '',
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
  purchasePrice: car.purchasePrice != null ? String(car.purchasePrice) : '',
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
  purchasePrice: f.purchasePrice ? parseInt(f.purchasePrice, 10) : undefined,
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

const StatCard = ({ label, value }: { label: string; value: string }) => (
  <div className="card-glass p-4">
    <p className="text-xs text-muted-foreground truncate">{label}</p>
    <p className="text-lg font-bold text-foreground leading-tight">{value}</p>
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
  const { data: importedOffers, isLoading: isImportsLoading } = useDealerImports();
  const { data: benchmarks, isLoading: isBenchmarksLoading } = useGarageBenchmarks();
  const { data: generations } = useCarGenerations();
  const createMutation = useCreateDealerCar();
  const updateMutation = useUpdateDealerCar();
  const refreshMutation = useRefreshImportedOffer();

  const [dialogOpen, setDialogOpen] = useState(false);
  const [importDialogOpen, setImportDialogOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<DealerCarResponse | null>(null);
  const [form, setForm] = useState<CarFormState>(emptyForm());
  const [purchasePriceTarget, setPurchasePriceTarget] = useState<DealerImportedOfferResponse | null>(null);
  const [search, setSearch] = useState('');

  /* unified inventory: manually-entered cars + mobile.bg imported offers */
  const items = useMemo((): GarageCardItem[] => [
    ...(cars ?? []).map(manualCarToItem),
    ...(importedOffers ?? []).map(importedOfferToItem),
  ], [cars, importedOffers]);

  const benchmarksByKey = useMemo(
    () => new Map((benchmarks ?? []).map(b => [benchmarkKeyOf(b), b])),
    [benchmarks],
  );

  /* search filters the visible grid only — stats above stay based on the full inventory */
  const filteredItems = useMemo(() => {
    const query = search.trim().toLowerCase();
    if (!query) return items;
    return items.filter(i => `${i.make} ${i.model}`.toLowerCase().includes(query));
  }, [items, search]);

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

  /* stats — combined manual + imported inventory */
  const stats = useMemo(() => {
    const total = items.length;
    const sold = items.filter(i => i.status === 'SOLD' || i.status === 'DELISTED').length;
    const withDays = items.filter(i => i.daysOnMarket != null);
    const avgDays = withDays.length
      ? Math.round(withDays.reduce((s, i) => s + (i.daysOnMarket ?? 0), 0) / withDays.length)
      : 0;
    // The one number worth acting on today: cars whose price is well off the market, or that
    // have already outlasted the slow end of their slice's sell time.
    const needsAttention = (benchmarks ?? []).filter(
      b => b.verdict === 'OVERPRICED' || b.verdict === 'UNDERPRICED' || b.aging,
    ).length;
    return { total, sold, avgDays, needsAttention };
  }, [items, benchmarks]);

  /* form handlers */
  const openAdd = () => { setEditTarget(null); setForm(emptyForm()); setDialogOpen(true); };
  const openEdit = (car: DealerCarResponse) => { setEditTarget(car); setForm(carToForm(car)); setDialogOpen(true); };

  const handleRefreshOffer = async (offer: DealerImportedOfferResponse) => {
    try {
      await refreshMutation.mutateAsync(offer.id);
      toast.success(t('garage.refreshedSuccess'));
    } catch (err) {
      if (isSessionExpiredError(err)) return;
      toast.error((err as Error).message || t('garage.refreshFailed'));
    }
  };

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
    if (form.purchasePrice && (isNaN(parseInt(form.purchasePrice, 10)) || parseInt(form.purchasePrice, 10) < 0))
      return toast.error(`${t('garage.purchasePrice')} е невалидна`);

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

  const combinedLoading = isLoading || isImportsLoading;

  return (
    <DashboardLayout>
      <AutoStartTour tourId="garageImport" ready={!combinedLoading} />
      <div className="space-y-6 max-w-7xl mx-auto animate-fade-in">

        <div className="flex items-start justify-between gap-4">
          <div>
            <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{t('garage.title')}</h1>
            <p className="text-muted-foreground mt-1 text-sm">{t('garage.subtitle')}</p>
          </div>
          <div className="flex items-center gap-2 flex-shrink-0">
            <Button data-tour="garage-import-button" variant="outline" onClick={() => setImportDialogOpen(true)} className="gap-2 flex-shrink-0">
              <MobileBgIcon className="h-4 w-4" />
              <span className="hidden sm:inline">{t('garage.importFromMobileBg')}</span>
            </Button>
            <Button data-tour="garage-add-button" onClick={openAdd} className="gap-2 flex-shrink-0">
              <Plus className="h-4 w-4" />
              <span className="hidden sm:inline">{t('garage.addCar')}</span>
            </Button>
          </div>
        </div>

        <ImportStatusBanner hidden={importDialogOpen} onRetry={() => setImportDialogOpen(true)} />

        <div data-tour="garage-cars" className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
          <StatCard label={t('garage.title')}        value={combinedLoading ? '—' : String(stats.total)} />
          <StatCard label={t('garage.statusSold')}   value={combinedLoading ? '—' : String(stats.sold)} />
          <StatCard label={t('garage.daysOnMarket')} value={combinedLoading ? '—' : stats.avgDays > 0 ? `${stats.avgDays}д` : '—'} />
          <StatCard label={t('garage.needsAttention')} value={isBenchmarksLoading ? '—' : String(stats.needsAttention)} />
        </div>

        {!combinedLoading && items.length > 0 && (
          <div className="relative max-w-sm">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-muted-foreground" />
            <Input
              value={search}
              onChange={e => setSearch(e.target.value)}
              placeholder={t('garage.searchPlaceholder')}
              className="pl-9"
            />
          </div>
        )}

        {combinedLoading ? (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[0, 1, 2, 3, 4, 5].map(i => <CarCardSkeleton key={i} />)}
          </div>
        ) : items.length === 0 ? (
          <div className="card-glass flex flex-col items-center justify-center py-24 text-center gap-5">
            <div className="w-16 h-16 rounded-2xl bg-primary/10 flex items-center justify-center">
              <Car className="h-8 w-8 text-primary/60" />
            </div>
            <div>
              <p className="text-base font-semibold text-foreground">{t('garage.noGarage')}</p>
              <p className="text-sm text-muted-foreground mt-1">{t('garage.noGarageDesc')}</p>
            </div>
            <div className="flex items-center gap-2">
              <Button variant="outline" onClick={() => setImportDialogOpen(true)} className="gap-2 flex-shrink-0">
                <MobileBgIcon className="h-4 w-4" />
                {t('garage.importFromMobileBg')}
              </Button>
              <Button onClick={openAdd} className="gap-2">
                <Plus className="h-4 w-4" />
                {t('garage.addCar')}
              </Button>
            </div>
          </div>
        ) : filteredItems.length === 0 ? (
          <div className="card-glass flex flex-col items-center justify-center py-16 text-center gap-2">
            <p className="text-sm text-muted-foreground">{t('garage.noSearchResults', { query: search })}</p>
          </div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {filteredItems.map((item, i) => (
              <CarCard
                key={item.id}
                item={item}
                index={i}
                onEdit={openEdit}
                onEditPurchasePrice={setPurchasePriceTarget}
                onRefresh={handleRefreshOffer}
                isRefreshing={refreshMutation.isPending && refreshMutation.variables === (item.raw as DealerImportedOfferResponse).id}
                benchmark={benchmarksByKey.get(item.benchmarkKey)}
                benchmarksLoading={isBenchmarksLoading}
                fmt={fmt}
                t={t}
              />
            ))}
          </div>
        )}
      </div>

      <ImportDialog open={importDialogOpen} onOpenChange={setImportDialogOpen} />

      <PurchasePriceDialog
        offerId={purchasePriceTarget?.id ?? null}
        initialValue={purchasePriceTarget?.purchasePrice ?? null}
        onClose={() => setPurchasePriceTarget(null)}
      />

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
  item: GarageCardItem;
  index: number;
  onEdit: (car: DealerCarResponse) => void;
  onEditPurchasePrice: (offer: DealerImportedOfferResponse) => void;
  onRefresh: (offer: DealerImportedOfferResponse) => void;
  isRefreshing: boolean;
  benchmark: GarageBenchmarkResponse | undefined;
  benchmarksLoading: boolean;
  fmt: (iso: string | null | undefined) => string | null;
  t: (key: string) => string;
}

const CarCard = ({
  item, index, onEdit, onEditPurchasePrice, onRefresh, isRefreshing,
  benchmark, benchmarksLoading, fmt, t,
}: CarCardProps) => {
  const isImported = item.source === 'imported';
  const isClosed = item.status === 'SOLD' || item.status === 'DELISTED';
  const meta = isImported
    ? IMPORTED_STATUS_META[(item.status as 'FOR_SALE' | 'DELISTED') ?? 'FOR_SALE'] ?? IMPORTED_STATUS_META.FOR_SALE
    : STATUS_META[(item.status as DealerCarStatus) ?? 'WAITING'] ?? STATUS_META.WAITING;

  const gearboxLabel = (val: string | null | undefined) => {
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
      className="card-glass overflow-hidden flex flex-col animate-fade-in group"
      style={{ animationDelay: `${index * 60}ms` }}
    >
      {item.photoUrl && (
        // mobile.bg only ever serves 280x210 photos, even in its own gallery. The wrapper has no
        // fixed size of its own — it just centers and hugs the image — so at its native size (or
        // shrunk to fit a narrow card) there's no leftover box to letterbox and nothing upscales.
        <div className="w-full flex justify-center pt-4 px-4 flex-shrink-0">
          <img src={item.photoUrl} alt="" className="max-w-full h-auto rounded-lg" />
        </div>
      )}
      <div className="p-5 flex flex-col gap-4">

      <div className="flex items-start justify-between gap-2">
        <div className="min-w-0">
          <div className="flex items-center gap-1.5 flex-wrap">
            <p className="text-base font-bold text-foreground leading-tight truncate">
              {item.make.charAt(0).toUpperCase() + item.make.slice(1)} {item.model}
            </p>
            {isImported && (
              <img
                src={mobileBgIconSrc}
                alt={t('garage.importedBadge')}
                title={t('garage.importedBadge')}
                className="h-4 w-4 rounded-sm flex-shrink-0"
              />
            )}
          </div>
          {item.generation && (
            <p className="text-xs text-muted-foreground mt-0.5 truncate">{item.generation}</p>
          )}
        </div>
        <span className={`flex-shrink-0 inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold border ${meta.color}`}>
          {t(meta.tKey)}
        </span>
      </div>

      <div className="flex items-center gap-2 flex-wrap">
        {item.year != null && (
          <span className="px-2 py-0.5 rounded bg-muted text-muted-foreground text-xs font-medium">{item.year}</span>
        )}
        {item.fuelType && (
          <span className="flex items-center gap-1 text-xs text-muted-foreground">
            <Fuel className="h-3 w-3" />
            {t(`fuel.${item.fuelType}`)}
          </span>
        )}
        {item.gearbox && (
          <span className="text-xs text-muted-foreground">{gearboxLabel(item.gearbox)}</span>
        )}
      </div>

      <div className="grid grid-cols-2 gap-2">
        {item.km != null && (
          <div className="flex items-center gap-1.5 text-sm">
            <Gauge className="h-3.5 w-3.5 text-muted-foreground flex-shrink-0" />
            <span className="text-foreground font-medium">{item.km.toLocaleString()}</span>
            <span className="text-muted-foreground text-xs">km</span>
          </div>
        )}
        {item.ps != null && (
          <div className="flex items-center gap-1.5 text-sm">
            <span className="text-foreground font-medium">{item.ps}</span>
            <span className="text-muted-foreground text-xs">PS</span>
            {item.awd && <span className="text-xs text-primary font-medium">AWD</span>}
          </div>
        )}
      </div>

      <div className="border-t border-border" />

      <div className="flex items-center justify-between">
        <div>
          <div className="flex items-center gap-1 text-foreground">
            <Euro className="h-4 w-4 text-muted-foreground" />
            <span className="text-xl font-bold">{item.price != null ? item.price.toLocaleString() : '—'}</span>
          </div>
          {item.purchasePrice != null && item.price != null ? (
            <p className="text-xs text-muted-foreground mt-0.5 flex items-center gap-1">
              <span>
                {t('garage.purchasePriceShort')}: {item.purchasePrice.toLocaleString()} € ·{' '}
                <span className={item.price - item.purchasePrice >= 0 ? 'text-green-600 dark:text-green-400' : 'text-destructive'}>
                  {item.price - item.purchasePrice >= 0 ? '+' : ''}{(item.price - item.purchasePrice).toLocaleString()} €
                </span>
              </span>
              {isImported && (
                <button
                  type="button"
                  onClick={() => onEditPurchasePrice(item.raw as DealerImportedOfferResponse)}
                  className="text-muted-foreground hover:text-foreground transition-colors"
                  aria-label={t('garage.purchasePrice')}
                >
                  <Pencil className="h-3 w-3" />
                </button>
              )}
            </p>
          ) : isImported && (
            <button
              type="button"
              onClick={() => onEditPurchasePrice(item.raw as DealerImportedOfferResponse)}
              className="text-xs text-primary hover:underline mt-0.5 flex items-center gap-1"
            >
              <Plus className="h-3 w-3" />
              {t('garage.addPurchasePrice')}
            </button>
          )}
          {item.daysOnMarket != null && (
            <p className="text-xs text-muted-foreground flex items-center gap-1 mt-0.5">
              <CalendarDays className="h-3 w-3" />
              {item.daysOnMarket} {t('garage.daysOnMarket').toLowerCase()}
            </p>
          )}
          {isClosed && item.soldAt && (
            <p className="text-xs text-muted-foreground mt-0.5">{fmt(item.soldAt)}</p>
          )}
        </div>
        {isImported ? (
          <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity">
            <Button
              size="sm"
              variant="outline"
              onClick={() => onRefresh(item.raw as DealerImportedOfferResponse)}
              disabled={isRefreshing}
              className="h-8 w-8 p-0"
              aria-label={t('garage.refreshOffer')}
              title={t('garage.refreshOffer')}
            >
              <RefreshCw className={`h-3.5 w-3.5 ${isRefreshing ? 'animate-spin' : ''}`} />
            </Button>
            {item.offerUrl && (
              <Button
                asChild
                size="sm"
                variant="outline"
                className="h-8 w-8 p-0"
              >
                <a href={item.offerUrl} target="_blank" rel="noopener noreferrer" aria-label={t('garage.viewOnMobileBg')}>
                  <ExternalLink className="h-3.5 w-3.5" />
                </a>
              </Button>
            )}
          </div>
        ) : (
          <Button
            size="sm"
            variant="outline"
            onClick={() => onEdit(item.raw as DealerCarResponse)}
            className="opacity-0 group-hover:opacity-100 transition-opacity h-8 w-8 p-0"
          >
            <Pencil className="h-3.5 w-3.5" />
          </Button>
        )}
      </div>

      {/* Only cars still on the market get a verdict — the API does not score closed ones,
          because their asking price is history and "sold" here means "delisted at ask". */}
      {!isClosed && (
        <MarketVerdict benchmark={benchmark} loading={benchmarksLoading && !benchmark} />
      )}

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

            <FormField label={`${t('garage.purchasePrice')} (€)`}>
              <Input type="number" min={0} value={form.purchasePrice} onChange={e => set('purchasePrice')(e.target.value)} placeholder="20000" />
              <p className="text-xs text-muted-foreground mt-1">{t('garage.purchasePriceHelp')}</p>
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
