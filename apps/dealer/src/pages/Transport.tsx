import { useId, useMemo, useState, type FormEvent, type ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { ArrowRight, PhoneCall, Truck } from 'lucide-react';
import { toast } from 'sonner';
import DashboardLayout from '@/components/layout/DashboardLayout';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Select,
  SelectContent,
  SelectGroup,
  SelectItem,
  SelectLabel,
  SelectSeparator,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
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
import { isSessionExpiredError } from '@/contexts/AuthContext';
import {
  useCloseTransportLoad,
  useCreateTransportLoad,
  useDeleteTransportLoad,
  useTransportLoads,
} from '@/hooks/useDashboard';
import { formatEur } from '@/lib/format';
import {
  FREQUENT_TRANSPORT_COUNTRIES,
  MAX_CAR_COUNT,
  TRANSPORT_COUNTRIES,
  countryName,
  emptyLoadForm,
  loadStatus,
  todayIso,
  toSaveLoadRequest,
  validateLoadForm,
  type LoadForm,
  type LoadFormField,
  type LoadStatus,
  type TransportLoad,
} from '@/lib/transportLoads';
import { cn } from '@/lib/utils';

/** "17 дек." / "17 Dec", read as a local date so no time zone moves it a day. */
const formatDay = (iso: string, lang: string) =>
  new Date(`${iso}T00:00:00`).toLocaleDateString(lang === 'en' ? 'en-GB' : 'bg-BG', { day: 'numeric', month: 'short' });

const formatRange = (from: string, to: string, lang: string) =>
  from === to ? formatDay(from, lang) : `${formatDay(from, lang)} – ${formatDay(to, lang)}`;

function CountrySelect({ id, value, onChange }: { id: string; value: string; onChange: (code: string) => void }) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const { frequent, rest } = useMemo(() => {
    const frequentCodes: readonly string[] = FREQUENT_TRANSPORT_COUNTRIES;
    const option = (code: string) => ({ code, name: countryName(code, lang) });
    return {
      frequent: FREQUENT_TRANSPORT_COUNTRIES.map(option),
      rest: TRANSPORT_COUNTRIES.filter((code) => !frequentCodes.includes(code))
        .map(option)
        .sort((a, b) => a.name.localeCompare(b.name, lang)),
    };
  }, [lang]);

  return (
    <Select value={value} onValueChange={onChange}>
      <SelectTrigger id={id} className="w-full sm:w-44">
        <SelectValue />
      </SelectTrigger>
      <SelectContent>
        <SelectGroup>
          <SelectLabel>{t('transport.frequent')}</SelectLabel>
          {frequent.map((c) => (
            <SelectItem key={c.code} value={c.code}>
              {c.name}
            </SelectItem>
          ))}
        </SelectGroup>
        <SelectSeparator />
        <SelectGroup>
          <SelectLabel>{t('transport.allCountries')}</SelectLabel>
          {rest.map((c) => (
            <SelectItem key={c.code} value={c.code}>
              {c.name}
            </SelectItem>
          ))}
        </SelectGroup>
      </SelectContent>
    </Select>
  );
}

function Field({
  id,
  label,
  optional,
  hint,
  error,
  children,
}: {
  id: string;
  label: string;
  optional?: boolean;
  hint?: string;
  error?: string;
  children: ReactNode;
}) {
  const { t } = useTranslation();
  return (
    <div className="space-y-1.5">
      <Label htmlFor={id} className="text-sm font-medium">
        {label}
        {optional && <span className="ml-1.5 font-normal text-muted-foreground">({t('transport.optional')})</span>}
      </Label>
      {children}
      {error ? (
        <p id={`${id}-error`} className="text-xs text-destructive">
          {error}
        </p>
      ) : (
        hint && <p className="text-xs text-muted-foreground">{hint}</p>
      )}
    </div>
  );
}

function NewLoadCard() {
  const { t } = useTranslation();
  const uid = useId();
  const id = (field: string) => `${uid}-${field}`;
  const [form, setForm] = useState<LoadForm>(emptyLoadForm);
  const [showErrors, setShowErrors] = useState(false);
  const create = useCreateTransportLoad();
  const today = todayIso();

  const errors = validateLoadForm(form, today);
  const errorFor = (field: LoadFormField) => {
    const code = showErrors ? errors[field] : undefined;
    return code ? t(`transport.errors.${code}`) : undefined;
  };
  const set = (field: LoadFormField) => (value: string) => setForm((f) => ({ ...f, [field]: value }));
  const inputProps = (field: LoadFormField) => ({
    id: id(field),
    value: form[field],
    onChange: (e: { target: { value: string } }) => set(field)(e.target.value),
    'aria-invalid': errorFor(field) ? true : undefined,
    'aria-describedby': errorFor(field) ? `${id(field)}-error` : undefined,
  });

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (Object.keys(errors).length > 0) {
      setShowErrors(true);
      return;
    }
    try {
      await create.mutateAsync(toSaveLoadRequest(form));
      toast.success(t('transport.created'));
      // Keep the route: a dealer often posts a second car on the same way.
      setForm((f) => ({ ...emptyLoadForm(), fromCountry: f.fromCountry, fromCity: f.fromCity, toCountry: f.toCountry, toCity: f.toCity }));
      setShowErrors(false);
    } catch (err) {
      if (isSessionExpiredError(err)) return;
      toast.error(t('transport.createFailed'), { description: (err as Error).message });
    }
  };

  return (
    <Card>
      <CardHeader className="pb-4">
        <CardTitle className="text-lg">{t('transport.formTitle')}</CardTitle>
      </CardHeader>
      <CardContent>
        <form onSubmit={submit} noValidate className="space-y-5">
          {(['from', 'to'] as const).map((end) => {
            const country = end === 'from' ? 'fromCountry' : 'toCountry';
            const city = end === 'from' ? 'fromCity' : 'toCity';
            return (
              <fieldset key={end} className="space-y-1.5">
                <legend className="text-sm font-medium">{t(`transport.${end}`)}</legend>
                <div className="flex flex-col gap-2 sm:flex-row">
                  <div>
                    <Label htmlFor={id(country)} className="sr-only">
                      {t('transport.country')}
                    </Label>
                    <CountrySelect id={id(country)} value={form[country]} onChange={set(country)} />
                  </div>
                  <div className="min-w-0 flex-1">
                    <Label htmlFor={id(city)} className="sr-only">
                      {t('transport.city')}
                    </Label>
                    <Input
                      {...inputProps(city)}
                      maxLength={100}
                      autoComplete="off"
                      placeholder={t(end === 'from' ? 'transport.cityPlaceholderFrom' : 'transport.cityPlaceholderTo')}
                    />
                  </div>
                </div>
                {errorFor(city) && (
                  <p id={`${id(city)}-error`} className="text-xs text-destructive">
                    {errorFor(city)}
                  </p>
                )}
              </fieldset>
            );
          })}

          <div className="grid gap-4 sm:grid-cols-2">
            <Field id={id('pickupFrom')} label={t('transport.pickupFrom')} error={errorFor('pickupFrom')}>
              <Input {...inputProps('pickupFrom')} type="date" min={today} />
            </Field>
            <Field id={id('pickupTo')} label={t('transport.pickupTo')} error={errorFor('pickupTo')}>
              <Input {...inputProps('pickupTo')} type="date" min={form.pickupFrom || today} />
            </Field>
          </div>
          <p className="-mt-3 text-xs text-muted-foreground">{t('transport.pickupHint')}</p>

          <Field id={id('carDescription')} label={t('transport.car')} error={errorFor('carDescription')}>
            <Input {...inputProps('carDescription')} maxLength={120} placeholder={t('transport.carPlaceholder')} />
          </Field>

          <div className="grid gap-4 sm:grid-cols-2">
            <Field id={id('carYear')} label={t('transport.year')} optional error={errorFor('carYear')}>
              <Input {...inputProps('carYear')} inputMode="numeric" maxLength={4} />
            </Field>
            <Field id={id('carCount')} label={t('transport.count')} error={errorFor('carCount')}>
              <Input {...inputProps('carCount')} type="number" min={1} max={MAX_CAR_COUNT} />
            </Field>
          </div>

          <Field
            id={id('pricePerCar')}
            label={t('transport.price')}
            optional
            hint={t('transport.priceHint')}
            error={errorFor('pricePerCar')}
          >
            <Input {...inputProps('pricePerCar')} inputMode="decimal" className="sm:w-44" />
          </Field>

          <Button type="submit" className="w-full sm:w-auto" disabled={create.isPending}>
            {create.isPending ? t('transport.submitting') : t('transport.submit')}
          </Button>
          <p className="text-xs leading-relaxed text-muted-foreground">{t('transport.privacyNote')}</p>
        </form>
      </CardContent>
    </Card>
  );
}

const STATUS_BADGE: Record<LoadStatus, { key: string; variant: 'default' | 'secondary' | 'outline' }> = {
  open: { key: 'transport.statusOpen', variant: 'default' },
  expired: { key: 'transport.statusExpired', variant: 'secondary' },
  closed: { key: 'transport.statusClosed', variant: 'outline' },
};

function LoadItem({ load, today, onDelete }: { load: TransportLoad; today: string; onDelete: (load: TransportLoad) => void }) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const close = useCloseTransportLoad();
  const status = loadStatus(load, today);
  const badge = STATUS_BADGE[status];
  const reveals = load.contactRevealCount ?? 0;
  const meta = [load.carYear, t('transport.cars', { count: load.carCount })].filter(Boolean).join(' · ');

  const onClose = async () => {
    try {
      await close.mutateAsync(load.id);
      toast.success(t('transport.closed'));
    } catch (err) {
      if (isSessionExpiredError(err)) return;
      toast.error(t('transport.actionFailed'));
    }
  };

  return (
    <li className={cn('rounded-lg border border-border p-4', status !== 'open' && 'bg-muted/30')}>
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="font-semibold leading-tight text-foreground">{load.carDescription}</p>
          <p className="mt-0.5 text-sm text-muted-foreground">{meta}</p>
        </div>
        <Badge variant={badge.variant} className="shrink-0">
          {t(badge.key)}
        </Badge>
      </div>

      <p className="mt-3 flex flex-wrap items-center gap-x-1.5 text-sm text-foreground">
        <span>
          {load.fromCity} <span className="text-muted-foreground">({countryName(load.fromCountry, lang)})</span>
        </span>
        <ArrowRight className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
        <span>
          {load.toCity} <span className="text-muted-foreground">({countryName(load.toCountry, lang)})</span>
        </span>
      </p>
      <p className="mt-1 text-sm text-muted-foreground">
        {t('transport.pickup', { range: formatRange(load.pickupFrom, load.pickupTo, lang) })}
        {' · '}
        {load.pricePerCar === null
          ? t('transport.noPrice')
          : t('transport.perCar', { price: formatEur(load.pricePerCar, lang) })}
      </p>

      <p className={cn('mt-3 flex items-center gap-1.5 text-sm', reveals > 0 ? 'font-medium text-primary' : 'text-muted-foreground')}>
        <PhoneCall className="h-3.5 w-3.5" aria-hidden="true" />
        {reveals > 0 ? t('transport.reveals', { count: reveals }) : t('transport.noReveals')}
      </p>

      <div className="mt-3 flex flex-wrap gap-2">
        {load.open && (
          <Button size="sm" variant="outline" onClick={onClose} disabled={close.isPending}>
            {t('transport.close')}
          </Button>
        )}
        <Button size="sm" variant="ghost" className="text-destructive hover:text-destructive" onClick={() => onDelete(load)}>
          {t('transport.delete')}
        </Button>
      </div>
    </li>
  );
}

function MyLoadsCard() {
  const { t } = useTranslation();
  const loads = useTransportLoads();
  const remove = useDeleteTransportLoad();
  const [deleting, setDeleting] = useState<TransportLoad | null>(null);
  const today = todayIso();

  const confirmDelete = async () => {
    if (!deleting) return;
    try {
      await remove.mutateAsync(deleting.id);
      toast.success(t('transport.deleted'));
    } catch (err) {
      if (!isSessionExpiredError(err)) toast.error(t('transport.actionFailed'));
    } finally {
      setDeleting(null);
    }
  };

  return (
    <Card>
      <CardHeader className="pb-4">
        <CardTitle className="flex items-center gap-2 text-lg">
          {t('transport.myLoads')}
          {loads.data && loads.data.length > 0 && (
            <span className="text-sm font-normal tabular-nums text-muted-foreground">{loads.data.length}</span>
          )}
        </CardTitle>
      </CardHeader>
      <CardContent>
        {loads.isPending ? (
          <div className="space-y-3">
            <Skeleton className="h-32 w-full" />
            <Skeleton className="h-32 w-full" />
          </div>
        ) : loads.isError ? (
          <div className="space-y-3 text-sm">
            <p className="text-muted-foreground">{t('transport.loadFailed')}</p>
            <Button size="sm" variant="outline" onClick={() => void loads.refetch()}>
              {t('transport.retry')}
            </Button>
          </div>
        ) : loads.data.length === 0 ? (
          <div className="flex flex-col items-center gap-3 py-8 text-center">
            <Truck className="h-8 w-8 text-muted-foreground/60" aria-hidden="true" />
            <p className="text-sm text-muted-foreground">{t('transport.empty')}</p>
          </div>
        ) : (
          <ul className="space-y-3">
            {loads.data.map((load) => (
              <LoadItem key={load.id} load={load} today={today} onDelete={setDeleting} />
            ))}
          </ul>
        )}
      </CardContent>

      <AlertDialog open={deleting !== null} onOpenChange={(open) => !open && setDeleting(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t('transport.deleteTitle')}</AlertDialogTitle>
            <AlertDialogDescription>
              {deleting?.carDescription}. {t('transport.deleteText')}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>{t('transport.cancel')}</AlertDialogCancel>
            <AlertDialogAction
              onClick={() => void confirmDelete()}
              className="bg-destructive text-destructive-foreground hover:bg-destructive/90"
            >
              {t('transport.delete')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </Card>
  );
}

/**
 * Превоз на коли: the dealer posts a car to move ("заявка"); every carrier sees it in their app,
 * those whose trips fit first, and calls. Dealers cannot search carriers' trips here yet, so
 * nothing on this page may suggest they can.
 */
export default function Transport() {
  const { t } = useTranslation();
  return (
    <DashboardLayout>
      <div className="mx-auto max-w-7xl space-y-6">
        <div>
          <h1 className="text-2xl font-bold text-foreground sm:text-3xl">{t('transport.title')}</h1>
          <p className="mt-1 max-w-3xl text-sm text-muted-foreground sm:text-base">{t('transport.subtitle')}</p>
        </div>
        <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,30rem)_minmax(0,1fr)]">
          <NewLoadCard />
          <MyLoadsCard />
        </div>
      </div>
    </DashboardLayout>
  );
}
