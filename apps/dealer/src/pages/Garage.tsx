import { useState, useMemo, useEffect } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import type { TFunction } from 'i18next';
import DashboardLayout from '@/components/layout/DashboardLayout';
import { useDealerCars, useCreateDealerCar, useUpdateDealerCar, useCarGenerations, useDealerImports, useRefreshImportedOffer, useGarageBenchmarks, useGenerationStats, useMarketDepth } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { DealerCarResponse, DealerImportedOfferResponse, GarageBenchmarkResponse, SaveDealerCarRequest } from '@/services/dashboardApi';
import { CarGenerationDto } from '@/types/dashboard';
import ImportDialog from '@/pages/garage/ImportDialog';
import ImportStatusBanner from '@/pages/garage/ImportStatusBanner';
import PurchasePriceDialog from '@/pages/garage/PurchasePriceDialog';
import MarketVerdict from '@/pages/garage/MarketVerdict';
import { GarageMarketContext } from '@/pages/garage/MarketContext';
import { carMarketNote, depthKey, indexDepth } from '@/lib/marketSignals';
import type { ModelSignal } from '@/types/market';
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
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog';
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu';
import { Car, Plus, Pencil, CalendarDays, Gauge, Fuel, ExternalLink, Search, RefreshCw, MoreHorizontal, CheckCircle2, AlertTriangle, X } from 'lucide-react';
import SearchableSelect from '@/components/dashboard/SearchableSelect';
import { formatEur, formatMake, formatNumber, fuelKey } from '@/lib/format';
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

const daysSince = (iso: string | null | undefined): number | null => {
  if (!iso) return null;
  const days = Math.floor((Date.now() - new Date(iso).getTime()) / (24 * 60 * 60 * 1000));
  return days >= 0 ? days : null;
};

/** Catalog keys are lowercase; a car saved as "BMW" should still land on the "bmw" entry. */
const matchKey = (keys: string[], value: string) =>
  keys.find(k => k === value) ?? keys.find(k => k.toLowerCase() === value.trim().toLowerCase()) ?? value;

// How far the asking price may sit from the model's typical price before the form asks the
// dealer to look again. Wide on purpose: it is there to catch an extra zero or a BGN amount,
// not to second-guess pricing.
const PRICE_SANITY_RATIO = 3;

type GarageFilter = 'all' | 'sold' | 'attention';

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

interface StatCardProps {
  label: string;
  value: string;
  /** Tiles that stand for a group of cars filter the grid to that group when clicked. */
  onClick?: () => void;
  active?: boolean;
  hint?: string;
}

const StatCard = ({ label, value, onClick, active, hint }: StatCardProps) => {
  const body = (
    <>
      <p className="text-xs text-muted-foreground truncate">{label}</p>
      <p className="text-lg font-bold text-foreground leading-tight">{value}</p>
    </>
  );
  if (!onClick) return <div className="card-glass p-4">{body}</div>;
  return (
    <button
      type="button"
      onClick={onClick}
      aria-pressed={active}
      title={hint}
      className={`card-glass p-4 text-left transition-colors hover:border-primary/40 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring ${
        active ? 'border-primary ring-1 ring-primary/40' : ''
      }`}
    >
      {body}
    </button>
  );
};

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
  const { data: marketDepth } = useMarketDepth();
  const depthIndex = useMemo(() => indexDepth(marketDepth?.models), [marketDepth]);
  const createMutation = useCreateDealerCar();
  const updateMutation = useUpdateDealerCar();
  const refreshMutation = useRefreshImportedOffer();

  const [dialogOpen, setDialogOpen] = useState(false);
  const [importDialogOpen, setImportDialogOpen] = useState(false);
  const [editTarget, setEditTarget] = useState<DealerCarResponse | null>(null);
  const [form, setForm] = useState<CarFormState>(emptyForm());
  const [purchasePriceTarget, setPurchasePriceTarget] = useState<DealerImportedOfferResponse | null>(null);
  const [search, setSearch] = useState('');
  const [filter, setFilter] = useState<GarageFilter>('all');
  const [soldTarget, setSoldTarget] = useState<DealerCarResponse | null>(null);
  // Set once the dealer has seen the "this price looks off" warning for the current value;
  // the second Save goes through.
  const [priceWarning, setPriceWarning] = useState<string | null>(null);
  const generationStats = useGenerationStats();
  const priceReference = generationStats(form.make, form.model, form.generation);

  /* Email deep links: ?import=1 opens the import dialog (storefront nudges, the import-failed
   * email), ?car=imported:123 / manual:45 scrolls to and highlights one car (the import-done
   * email's highlight). Both are consumed once and dropped from the URL, so a refresh or a
   * shared link does not replay them. */
  const [searchParams, setSearchParams] = useSearchParams();
  const [highlightKey, setHighlightKey] = useState<string | null>(null);
  const [pendingCarKey, setPendingCarKey] = useState<string | null>(null);

  useEffect(() => {
    const wantsImport = searchParams.get('import') === '1';
    const car = searchParams.get('car');
    if (!wantsImport && !car) return;
    if (wantsImport) setImportDialogOpen(true);
    if (car) {
      const [source, id] = car.split(':');
      if (id && (source === 'imported' || source === 'manual')) {
        setPendingCarKey(`${source.toUpperCase()}-${id}`);
        setFilter('all');
        setSearch('');
      }
    }
    const next = new URLSearchParams(searchParams);
    next.delete('import');
    next.delete('car');
    setSearchParams(next, { replace: true });
  }, [searchParams, setSearchParams]);

  /* unified inventory: manually-entered cars + mobile.bg imported offers */
  const items = useMemo((): GarageCardItem[] => [
    ...(cars ?? []).map(manualCarToItem),
    ...(importedOffers ?? []).map(importedOfferToItem),
  ], [cars, importedOffers]);

  const combinedLoadingForLink = isLoading || isImportsLoading;

  const benchmarksByKey = useMemo(
    () => new Map((benchmarks ?? []).map(b => [benchmarkKeyOf(b), b])),
    [benchmarks],
  );

  /* search and the KPI filter narrow the visible grid only — stats above stay based on the full inventory */
  const filteredItems = useMemo(() => {
    const query = search.trim().toLowerCase();
    return items.filter(i => {
      if (query && !`${i.make} ${i.model}`.toLowerCase().includes(query)) return false;
      if (filter === 'sold') return i.status === 'SOLD' || i.status === 'DELISTED';
      if (filter === 'attention') {
        const b = benchmarksByKey.get(i.benchmarkKey);
        return !!b && (b.verdict === 'OVERPRICED' || b.verdict === 'UNDERPRICED' || b.aging);
      }
      return true;
    });
  }, [items, search, filter, benchmarksByKey]);

  const toggleFilter = (next: GarageFilter) => setFilter(f => (f === next ? 'all' : next));

  // Runs once the inventory has loaded: a car that has since sold or been removed gets a short
  // note instead of a silent no-op.
  useEffect(() => {
    if (!pendingCarKey || combinedLoadingForLink) return;
    const key = pendingCarKey;
    setPendingCarKey(null);
    if (!items.some(i => i.benchmarkKey === key)) {
      toast.info(t('garage.linkedCarGone'));
      return;
    }
    setHighlightKey(key);
    requestAnimationFrame(() => {
      document.querySelector(`[data-garage-key="${key}"]`)?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    });
    const timer = setTimeout(() => setHighlightKey(null), 4000);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pendingCarKey, combinedLoadingForLink, items]);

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
    // daysOnMarket is publish → sold, so it only means something for cars that did sell.
    const withDays = items.filter(i => i.daysOnMarket != null && (i.status === 'SOLD' || i.status === 'DELISTED'));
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
  const openAdd = () => { setEditTarget(null); setForm(emptyForm()); setPriceWarning(null); setDialogOpen(true); };
  const openEdit = (car: DealerCarResponse) => {
    const f = carToForm(car);
    const makeKey = matchKey(Object.keys(generations ?? {}), f.make);
    const modelKey = matchKey(Object.keys(generations?.[makeKey] ?? {}), f.model);
    setEditTarget(car);
    setForm({ ...f, make: makeKey, model: modelKey });
    setPriceWarning(null);
    setDialogOpen(true);
  };

  const handleRefreshOffer = async (offer: DealerImportedOfferResponse) => {
    try {
      await refreshMutation.mutateAsync(offer.id);
      toast.success(t('garage.refreshedSuccess'));
    } catch (err) {
      if (isSessionExpiredError(err)) return;
      toast.error((err as Error).message || t('garage.refreshFailed'));
    }
  };

  const set = (field: keyof CarFormState) => (value: string | boolean) => {
    if (field === 'price') setPriceWarning(null);
    setForm(prev => ({ ...prev, [field]: value }));
  };

  const handleMakeChange = (value: string) =>
    setForm(prev => ({ ...prev, make: value, model: '', generation: '', year: '' }));

  // Same as the search picker: a model with one generation has nothing to choose.
  const handleModelChange = (value: string) => {
    const gens = generations?.[form.make]?.[value] ?? [];
    setForm(prev => ({ ...prev, model: value, generation: gens.length === 1 ? gens[0].generation : '', year: '' }));
  };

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

    const required = (key: string) => toast.error(t('garage.requiredField', { field: t(key) }));
    const invalid = (key: string) => toast.error(t('garage.invalidField', { field: t(key) }));

    if (!form.make)                         return required('garage.make');
    if (!form.model)                        return required('garage.model');
    if (isNaN(yearNum) || yearNum < 1900 || yearNum > 2100)  return toast.error(t('garage.yearRangeError', { field: t('garage.year') }));
    if (isNaN(kmNum)   || kmNum < 0)        return invalid('garage.km');
    if (isNaN(psNum)   || psNum < 0)        return invalid('garage.ps');
    if (isNaN(priceNum) || priceNum < 0)    return invalid('garage.price');
    if (form.purchasePrice && (isNaN(parseInt(form.purchasePrice, 10)) || parseInt(form.purchasePrice, 10) < 0))
      return invalid('garage.purchasePrice');

    // €130 000 for a 2014 3 Series is almost always an extra zero or a BGN figure. Ask once,
    // inline, before it lands in the garage and skews every number on the card.
    const typical = priceReference?.stats.priceMedian;
    if (typical && priceWarning == null && form.status !== 'SOLD') {
      const ratio = priceNum / typical;
      if (ratio >= PRICE_SANITY_RATIO || ratio <= 1 / PRICE_SANITY_RATIO) {
        const shown = ratio >= 1 ? ratio : 1 / ratio;
        setPriceWarning(
          t(ratio >= 1 ? 'garage.priceCheckHigh' : 'garage.priceCheckLow', {
            ratio: shown.toFixed(shown >= 10 ? 0 : 1),
            market: formatEur(typical),
          }),
        );
        return;
      }
    }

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

  const handleMarkSold = async () => {
    if (!soldTarget) return;
    try {
      await updateMutation.mutateAsync({
        id: soldTarget.id,
        data: formToRequest({ ...carToForm(soldTarget), status: 'SOLD', soldAt: TODAY }),
      });
      toast.success(t('garage.markedSoldSuccess'));
    } catch (err) {
      if (!isSessionExpiredError(err)) toast.error((err as Error).message || t('garage.failedToSave'));
    } finally {
      setSoldTarget(null);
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

        <GarageMarketContext
          cars={items.filter(i => i.status !== 'SOLD' && i.status !== 'DELISTED')}
          depth={depthIndex}
        />

        <div data-tour="garage-cars" className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
          <StatCard
            label={t('garage.kpiTotal')}
            value={combinedLoading ? '—' : String(stats.total)}
            onClick={() => setFilter('all')}
            active={filter === 'all'}
            hint={t('garage.clearFilter')}
          />
          <StatCard
            label={t('garage.kpiSold')}
            value={combinedLoading ? '—' : String(stats.sold)}
            onClick={() => toggleFilter('sold')}
            active={filter === 'sold'}
            hint={t('garage.kpiFilterHint')}
          />
          <StatCard
            label={t('garage.kpiAvgDaysToSell')}
            value={combinedLoading ? '—' : stats.avgDays > 0 ? `${stats.avgDays} ${t('dashboard.days')}` : '—'}
          />
          <StatCard
            label={t('garage.needsAttention')}
            value={isBenchmarksLoading ? '—' : String(stats.needsAttention)}
            onClick={() => toggleFilter('attention')}
            active={filter === 'attention'}
            hint={t('garage.kpiFilterHint')}
          />
        </div>

        {!combinedLoading && items.length > 0 && (
          <div className="flex flex-wrap items-center gap-3">
            <div className="relative w-full max-w-sm">
              <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-4 w-4 text-muted-foreground" />
              <Input
                value={search}
                onChange={e => setSearch(e.target.value)}
                placeholder={t('garage.searchPlaceholder')}
                aria-label={t('garage.searchPlaceholder')}
                className="pl-9"
              />
            </div>
            {filter !== 'all' && (
              <span className="inline-flex items-center gap-1 pl-3 pr-1 py-1 rounded-full text-xs bg-primary/10 text-primary border border-primary/20 font-medium">
                {t('garage.showingFiltered', {
                  label: filter === 'sold' ? t('garage.kpiSold') : t('garage.needsAttention'),
                })}
                <button
                  type="button"
                  onClick={() => setFilter('all')}
                  aria-label={t('garage.clearFilter')}
                  className="rounded-full p-0.5 hover:bg-primary/20"
                >
                  <X className="h-3 w-3" />
                </button>
              </span>
            )}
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
            <p className="text-sm text-muted-foreground">
              {search.trim() ? t('garage.noSearchResults', { query: search }) : t('garage.noFilterResults')}
            </p>
          </div>
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {filteredItems.map((item, i) => (
              <CarCard
                key={item.id}
                item={item}
                index={i}
                onEdit={openEdit}
                onMarkSold={setSoldTarget}
                onEditPurchasePrice={setPurchasePriceTarget}
                onRefresh={handleRefreshOffer}
                isRefreshing={refreshMutation.isPending && refreshMutation.variables === (item.raw as DealerImportedOfferResponse).id}
                benchmark={benchmarksByKey.get(item.benchmarkKey)}
                marketDepth={depthIndex.get(depthKey(item.make, item.model))}
                benchmarksLoading={isBenchmarksLoading}
                highlighted={highlightKey === item.benchmarkKey}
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
        priceWarning={priceWarning}
        catalogLoaded={!!generations}
        t={t}
      />

      <AlertDialog open={!!soldTarget} onOpenChange={open => !open && setSoldTarget(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('garage.markSoldTitle')}</AlertDialogTitle>
            <AlertDialogDescription>
              {soldTarget && `${formatMake(soldTarget.make)} ${soldTarget.model} · ${formatEur(soldTarget.price)}. `}
              {t('garage.markSoldDesc')}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>{t('garage.cancel')}</AlertDialogCancel>
            <AlertDialogAction onClick={handleMarkSold}>{t('garage.markSoldConfirm')}</AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </DashboardLayout>
  );
};

/* ── Car Card ── */
interface CarCardProps {
  item: GarageCardItem;
  index: number;
  onEdit: (car: DealerCarResponse) => void;
  onMarkSold: (car: DealerCarResponse) => void;
  onEditPurchasePrice: (offer: DealerImportedOfferResponse) => void;
  onRefresh: (offer: DealerImportedOfferResponse) => void;
  isRefreshing: boolean;
  benchmark: GarageBenchmarkResponse | undefined;
  benchmarksLoading: boolean;
  /** Model-level supply cover, for the context line under the verdict. */
  marketDepth?: ModelSignal;
  fmt: (iso: string | null | undefined) => string | null;
  t: TFunction;
  /** Briefly ringed when an email link pointed at this car. */
  highlighted?: boolean;
}

const CarCard = ({
  item, index, onEdit, onMarkSold, onEditPurchasePrice, onRefresh, isRefreshing,
  benchmark, benchmarksLoading, marketDepth, fmt, t, highlighted,
}: CarCardProps) => {
  const { i18n } = useTranslation();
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
    return map[val.toLowerCase()] ?? val;
  };

  // One "how long" line per card. Active cars used to show publish→sold days (left over from an
  // earlier status) right above the verdict's publish→today age — "17 days" and "120 days" on
  // the same card. Sold cars show how long they took; active ones how long they have been up,
  // unless the verdict below already says it with its market rank.
  const raw = item.raw as DealerCarResponse;
  const listedDays = !isClosed && !isImported ? daysSince(raw.publishedAt) : null;
  const verdictShowsAge = !!benchmark && benchmark.agingVerdict !== 'UNKNOWN' && benchmark.daysListed != null;
  const ageLine = isClosed
    ? item.daysOnMarket != null ? t('garage.soldAfter', { days: item.daysOnMarket }) : null
    : !verdictShowsAge && listedDays != null ? t('garage.listedFor', { days: listedDays }) : null;

  const canMarkSold = !isImported && !isClosed;

  return (
    <div
      data-garage-key={item.benchmarkKey}
      className={`card-glass overflow-hidden flex flex-col animate-fade-in transition-shadow duration-500 ${highlighted ? 'ring-2 ring-primary ring-offset-2 ring-offset-background' : ''}`}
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
              {formatMake(item.make)} {item.model}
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
        <div className="flex items-center gap-1 flex-shrink-0">
          <span className={`inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold border ${meta.color}`}>
            {t(meta.tKey)}
          </span>
          {/* Actions are always visible now — they used to appear only on hover, which hid them
              from anyone who didn't think to hover and from every touch screen. */}
          {isImported ? (
            <>
              <Button
                size="sm"
                variant="ghost"
                onClick={() => onRefresh(item.raw as DealerImportedOfferResponse)}
                disabled={isRefreshing}
                className="h-8 w-8 p-0"
                aria-label={t('garage.refreshOffer')}
                title={t('garage.refreshOffer')}
              >
                <RefreshCw className={`h-3.5 w-3.5 ${isRefreshing ? 'animate-spin' : ''}`} />
              </Button>
              {item.offerUrl && (
                <Button asChild size="sm" variant="ghost" className="h-8 w-8 p-0">
                  <a
                    href={item.offerUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    aria-label={t('garage.viewOnMobileBg')}
                    title={t('garage.viewOnMobileBg')}
                  >
                    <ExternalLink className="h-3.5 w-3.5" />
                  </a>
                </Button>
              )}
            </>
          ) : (
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <Button size="sm" variant="ghost" className="h-8 w-8 p-0" aria-label={t('garage.actions')} title={t('garage.actions')}>
                  <MoreHorizontal className="h-4 w-4" />
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end">
                <DropdownMenuItem onClick={() => onEdit(raw)}>
                  <Pencil className="h-3.5 w-3.5 mr-2" />
                  {t('garage.edit')}
                </DropdownMenuItem>
                {canMarkSold && (
                  <DropdownMenuItem onClick={() => onMarkSold(raw)}>
                    <CheckCircle2 className="h-3.5 w-3.5 mr-2" />
                    {t('garage.markSold')}
                  </DropdownMenuItem>
                )}
              </DropdownMenuContent>
            </DropdownMenu>
          )}
        </div>
      </div>

      <div className="flex items-center gap-2 flex-wrap">
        {item.year != null && (
          <span className="px-2 py-0.5 rounded bg-muted text-muted-foreground text-xs font-medium">{item.year}</span>
        )}
        {item.fuelType && (
          <span className="flex items-center gap-1 text-xs text-muted-foreground">
            <Fuel className="h-3 w-3" />
            {t(`fuel.${fuelKey(item.fuelType)}`, { defaultValue: item.fuelType })}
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
            <span className="text-foreground font-medium tabular-nums">{formatNumber(item.km)}</span>
            <span className="text-muted-foreground text-xs">km</span>
          </div>
        )}
        {item.ps != null && (
          <div className="flex items-center gap-1.5 text-sm">
            <span className="text-foreground font-medium tabular-nums">{item.ps}</span>
            <span className="text-muted-foreground text-xs">{t('analyticsDetail.psUnit')}</span>
            {item.awd && <span className="text-xs text-primary font-medium">4x4</span>}
          </div>
        )}
      </div>

      <div className="border-t border-border" />

      <div>
        <p className="text-xl font-bold text-foreground tabular-nums">{formatEur(item.price)}</p>
        {item.purchasePrice != null && item.price != null ? (
          <p className="text-xs text-muted-foreground mt-0.5 flex items-center gap-1">
            <span>
              {t('garage.purchasePriceShort')}: {formatEur(item.purchasePrice)} ·{' '}
              <span className={item.price - item.purchasePrice >= 0 ? 'text-green-600 dark:text-green-400' : 'text-destructive'}>
                {item.price - item.purchasePrice >= 0 ? '+' : '−'}{formatEur(Math.abs(item.price - item.purchasePrice))}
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
        {ageLine && (
          <p className="text-xs text-muted-foreground flex items-center gap-1 mt-0.5">
            <CalendarDays className="h-3 w-3" />
            {ageLine}
          </p>
        )}
        {isClosed && item.soldAt && (
          <p className="text-xs text-muted-foreground mt-0.5">{fmt(item.soldAt)}</p>
        )}
      </div>

      {/* Only cars still on the market get a verdict — the API does not score closed ones,
          because their asking price is history and "sold" here means "delisted at ask". */}
      {!isClosed && (
        <MarketVerdict
          benchmark={benchmark}
          loading={benchmarksLoading && !benchmark}
          imported={isImported}
          onFixPrice={isImported ? undefined : () => onEdit(raw)}
        />
      )}
      {!isClosed && (() => {
        const note = carMarketNote(t, i18n.language, marketDepth, benchmark);
        return note ? <p className="text-xs text-muted-foreground border-t border-border/40 pt-2">{note}</p> : null;
      })()}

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
  priceWarning: string | null;
  catalogLoaded: boolean;
  t: TFunction;
}

const CarFormDialog = ({
  open, onClose, editTarget, form, makes, models, genDtos, yearOptions,
  set, handleMakeChange, handleModelChange, handleGenerationChange,
  handleStatusChange, handleSubmit, isBusy, priceWarning, catalogLoaded, t,
}: CarFormDialogProps) => {
  // Model and generation used to fall back to free text whenever their list was empty — which
  // included "no make picked yet", so the form opened with text boxes reading "3 Series" and
  // "E90". Free text is now only for a make our catalog genuinely doesn't have (older cars).
  const makeInCatalog = !form.make || makes.includes(form.make);
  const freeTextModel = catalogLoaded && !makeInCatalog;
  const freeTextGeneration = freeTextModel || (!!form.model && genDtos.length === 0);

  return (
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
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">

            <FormField label={t('garage.make')} required>
              <SearchableSelect
                value={form.make}
                onChange={handleMakeChange}
                options={[
                  ...makes.map(m => ({ value: m, label: formatMake(m) })),
                  // A legacy car whose make isn't in the catalog keeps showing what it was saved with.
                  ...(!makeInCatalog ? [{ value: form.make, label: formatMake(form.make) }] : []),
                ]}
                placeholder={t('carPicker.makePlaceholder')}
                searchPlaceholder={t('carPicker.makeSearch')}
                emptyText={t('carPicker.noResults')}
                loading={!catalogLoaded}
              />
            </FormField>

            <FormField label={t('garage.model')} required>
              {freeTextModel ? (
                <Input value={form.model} onChange={e => set('model')(e.target.value)} placeholder={t('garage.placeholderFreeText')} />
              ) : (
                <SearchableSelect
                  value={form.model}
                  onChange={handleModelChange}
                  options={models.map(m => ({ value: m, label: m }))}
                  placeholder={form.make ? t('carPicker.modelPlaceholder') : t('carPicker.selectMakeFirst')}
                  searchPlaceholder={t('carPicker.modelSearch')}
                  emptyText={t('carPicker.noResults')}
                  disabled={!form.make}
                />
              )}
            </FormField>

            <FormField label={t('garage.generation')}>
              {freeTextGeneration ? (
                <Input value={form.generation} onChange={e => set('generation')(e.target.value)} placeholder={t('garage.placeholderFreeText')} />
              ) : (
                <SearchableSelect
                  value={form.generation}
                  onChange={handleGenerationChange}
                  options={genDtos.map(g => ({
                    value: g.generation,
                    label: `${g.generation} · ${g.startYear}–${g.endYear ?? t('common.present')}`,
                  }))}
                  placeholder={form.model ? t('carPicker.generationPlaceholder') : t('carPicker.selectModelFirst')}
                  searchPlaceholder={t('carPicker.generationSearch')}
                  emptyText={t('carPicker.noResults')}
                  disabled={!form.model}
                />
              )}
            </FormField>

            <FormField label={t('garage.year')} required>
              {yearOptions.length > 0 ? (
                <Select value={form.year} onValueChange={val => set('year')(val)} disabled={!form.generation}>
                  <SelectTrigger><SelectValue placeholder={t('garage.year')} /></SelectTrigger>
                  <SelectContent>{yearOptions.map(y => <SelectItem key={y} value={String(y)}>{y}</SelectItem>)}</SelectContent>
                </Select>
              ) : (
                <Input
                  type="number"
                  min={1900}
                  max={2100}
                  value={form.year}
                  onChange={e => set('year')(e.target.value)}
                  placeholder={t('garage.placeholderYear')}
                  disabled={genDtos.length > 0 && !form.generation}
                />
              )}
            </FormField>

          </div>
          {freeTextModel && <p className="text-xs text-muted-foreground">{t('garage.notInCatalog')}</p>}
        </section>

        {/* Specs */}
        <section className="space-y-3">
          <p className="text-xs font-semibold text-muted-foreground uppercase tracking-widest">{t('garage.sectionSpecs')}</p>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">

            <FormField label={t('garage.km')} required>
              <Input type="number" inputMode="numeric" min={0} value={form.km} onChange={e => set('km')(e.target.value)} placeholder={t('garage.placeholderKm')} />
            </FormField>

            <FormField label={t('garage.ps')} required>
              <Input type="number" inputMode="numeric" min={0} value={form.ps} onChange={e => set('ps')(e.target.value)} placeholder={t('garage.placeholderPs')} />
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
              <Input type="number" inputMode="numeric" min={0} value={form.engineSize} onChange={e => set('engineSize')(e.target.value)} placeholder={t('garage.placeholderEngine')} />
            </FormField>

            <FormField label={t('garage.color')}>
              <Input value={form.color} onChange={e => set('color')(e.target.value)} placeholder={t('garage.placeholderColor')} />
            </FormField>

            <div className="sm:col-span-2 flex items-center gap-2.5 pt-1">
              <Checkbox id="awd" checked={form.awd} onCheckedChange={checked => set('awd')(!!checked)} />
              <Label htmlFor="awd" className="cursor-pointer text-sm">{t('garage.awd')}</Label>
            </div>

          </div>
        </section>

        {/* Sale */}
        <section className="space-y-3">
          <p className="text-xs font-semibold text-muted-foreground uppercase tracking-widest">{t('garage.sectionSale')}</p>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">

            <FormField label={`${t('garage.price')} (€)`} required>
              <Input
                type="number"
                inputMode="numeric"
                min={0}
                value={form.price}
                onChange={e => set('price')(e.target.value)}
                placeholder={t('garage.placeholderPrice')}
                aria-invalid={!!priceWarning}
                className={priceWarning ? 'border-amber-500 focus-visible:ring-amber-500' : undefined}
              />
            </FormField>

            <FormField label={`${t('garage.purchasePrice')} (€)`}>
              <Input type="number" inputMode="numeric" min={0} value={form.purchasePrice} onChange={e => set('purchasePrice')(e.target.value)} placeholder={t('garage.placeholderPurchase')} />
              <p className="text-xs text-muted-foreground mt-1">{t('garage.purchasePriceHelp')}</p>
            </FormField>

            {priceWarning && (
              <div role="alert" className="sm:col-span-2 flex items-start gap-2 rounded-lg border border-amber-500/40 bg-amber-500/10 p-3 text-sm text-amber-700 dark:text-amber-300">
                <AlertTriangle className="h-4 w-4 mt-0.5 shrink-0" />
                <span>{priceWarning}</span>
              </div>
            )}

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
                      {(isFinal ? [savedStatus as DealerCarStatus] : selectable).map(s => (
                        <SelectItem key={s} value={s}>{t(STATUS_META[s].tKey)}</SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                );
              })()}
            </FormField>

            <FormField label={t('garage.publishedAt')}>
              <Input type="date" value={form.publishedAt} max={TODAY} onChange={e => set('publishedAt')(e.target.value)} />
            </FormField>

            {/* Only a sold car has a sale date; the field used to sit there greyed out for every other status. */}
            {form.status === 'SOLD' && (
              <FormField label={t('garage.soldAt')}>
                <Input
                  type="date"
                  value={form.soldAt}
                  max={TODAY}
                  onChange={e => set('soldAt')(e.target.value)}
                />
              </FormField>
            )}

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
};

export default Garage;
