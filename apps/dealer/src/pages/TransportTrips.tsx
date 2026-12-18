import { useEffect, useId, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { toast } from 'sonner';
import DashboardLayout from '@/components/layout/DashboardLayout';
import { Skeleton } from '@/components/ui/skeleton';
import { CountrySelect } from '@/components/transport/CountrySelect';
import { TransportHeader } from '@/components/transport/TransportHeader';
import { TripCard } from '@/components/transport/TripCard';
import { useLoadTrips, useTransportLoads, useTripSearch } from '@/hooks/useDashboard';
import { formatDayRange, isValidIsoDate } from '@/lib/transportDates';
import { carsText, loadStatus, loadTitle, todayIso, type TransportLoad } from '@/lib/transportLoads';
import {
  hasTripFilters,
  newLoadSearch,
  parseTripSearch,
  searchForLoad,
  tripSearchParams,
  type TripSearch,
} from '@/lib/transportTrips';
import { cn } from '@/lib/utils';
import { isNotFoundError } from '@/services/dashboardApi';

const TRIPS_PATH = '/transport/trips';

const tripsLink = (search: TripSearch) => {
  const query = tripSearchParams(search).toString();
  return query ? `${TRIPS_PATH}?${query}` : TRIPS_PATH;
};

/**
 * The first day a trip may leave. Typing a date passes through days that aren't meant ("0002-12-20"
 * on the way to 2027), so the field keeps its own draft and only a real day from today on reaches
 * the address; leaving the field with anything else puts the searched day back.
 */
function AfterField({ id, after, today, onChange }: { id: string; after: string | null; today: string; onChange: (after: string | null) => void }) {
  const shown = after ?? today;
  const [draft, setDraft] = useState(shown);
  useEffect(() => setDraft(shown), [shown]);
  return (
    <input
      id={id}
      type="date"
      className="input"
      min={today}
      value={draft}
      onChange={(event) => {
        const value = event.target.value;
        setDraft(value);
        // Today or an emptied field both mean "from today", which the address leaves out.
        if (value === '' || value === today) onChange(null);
        else if (isValidIsoDate(value) && value > today) onChange(value);
      }}
      onBlur={() => setDraft(shown)}
    />
  );
}

/** From, to and the first day, all optional; every change goes into the address, replacing it. */
function TripFilters({ search, today, onChange }: { search: TripSearch; today: string; onChange: (next: TripSearch) => void }) {
  const { t } = useTranslation();
  const ids = useId();
  const set = (patch: Partial<TripSearch>) => onChange({ ...search, ...patch });
  return (
    <form
      role="search"
      aria-label={t('transport.trips.searchLabel')}
      className="card mt-6 p-4 sm:p-5"
      onSubmit={(event) => event.preventDefault()}
    >
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)_minmax(0,13rem)]">
        <div>
          <label htmlFor={`${ids}-from`} className="field-label">
            {t('transport.from')}
          </label>
          <CountrySelect
            id={`${ids}-from`}
            value={search.from ?? ''}
            anyLabel={t('transport.trips.anyCountry')}
            onChange={(code) => set({ from: code || null })}
          />
        </div>
        <div>
          <label htmlFor={`${ids}-to`} className="field-label">
            {t('transport.to')}
          </label>
          <CountrySelect
            id={`${ids}-to`}
            value={search.to ?? ''}
            anyLabel={t('transport.trips.anyCountry')}
            onChange={(code) => set({ to: code || null })}
          />
        </div>
        <div className="sm:col-span-2 lg:col-span-1">
          <label htmlFor={`${ids}-after`} className="field-label">
            {t('transport.trips.after')}
          </label>
          <AfterField id={`${ids}-after`} after={search.after} today={today} onChange={(after) => set({ after })} />
        </div>
      </div>
      <div className="mt-2 flex flex-wrap items-center gap-x-5">
        <button type="button" className="btn-quiet" onClick={() => set({ from: search.to, to: search.from })}>
          {t('transport.swap')}
        </button>
        {hasTripFilters(search) && (
          <button type="button" className="btn-quiet" onClick={() => onChange({ from: null, to: null, after: null })}>
            {t('transport.trips.clear')}
          </button>
        )}
      </div>
    </form>
  );
}

/** The dealer's open loads as shortcuts: each opens the trips that fit it, with how many there are. */
function LoadShortcuts({ loads }: { loads: readonly TransportLoad[] }) {
  const { t } = useTranslation();
  const labelId = useId();
  return (
    <nav aria-labelledby={labelId} className="mt-4 flex flex-wrap items-center gap-2">
      <span id={labelId} className="mr-1 text-sm text-muted-foreground">
        {t('transport.trips.yourLoads')}
      </span>
      {loads.map((load) => {
        const count = load.matchingTripIds.length;
        return (
          <Link
            key={load.id}
            to={`${TRIPS_PATH}?load=${load.id}`}
            aria-label={t('transport.tripsFitLabel', { count, title: loadTitle(load) })}
            className="btn-small"
          >
            {loadTitle(load)}
            <span aria-hidden="true" className="segmented-count">
              {count}
            </span>
          </Link>
        );
      })}
    </nav>
  );
}

/** Which load the list is for, and the way back to every trip. */
function LoadBanner({ load }: { load: TransportLoad }) {
  const { t, i18n } = useTranslation();
  return (
    <section className="card mt-6 flex flex-wrap items-center justify-between gap-x-6 gap-y-3 p-4 sm:px-5">
      <div className="min-w-0">
        <p className="text-sm text-muted-foreground">{t('transport.trips.forLoad')}</p>
        <h2 className="mt-0.5 text-[1.375rem] leading-tight">{loadTitle(load)}</h2>
        <p className="mt-0.5 truncate text-sm text-muted-foreground">
          {t('transport.pickup', { range: formatDayRange(load.pickupFrom, load.pickupTo, i18n.language) })} ·{' '}
          {carsText(load.cars)}
        </p>
      </div>
      <Link to={TRIPS_PATH} className="btn-small">
        {t('transport.trips.allTrips')}
      </Link>
    </section>
  );
}

function EmptyTrips({ search, load, today }: { search: TripSearch; load?: TransportLoad; today: string }) {
  const { t } = useTranslation();
  if (load) {
    const over = loadStatus(load, today) !== 'open';
    return (
      <div className="card mt-6 p-5 sm:p-6">
        <h2 className="text-[1.375rem]">{t(over ? 'transport.trips.loadOverTitle' : 'transport.trips.emptyLoadTitle')}</h2>
        <p className="mt-1.5 max-w-[40rem] text-muted-foreground">
          {t(over ? 'transport.trips.loadOverText' : 'transport.trips.emptyLoadText')}
        </p>
        <Link to={tripsLink(searchForLoad(load))} className="btn-small mt-5">
          {t('transport.trips.seeRoute')}
        </Link>
      </div>
    );
  }
  const filtered = hasTripFilters(search);
  return (
    <div className="card mt-6 p-5 sm:p-6">
      <h2 className="text-[1.375rem]">{t(filtered ? 'transport.trips.emptyFilteredTitle' : 'transport.trips.emptyAllTitle')}</h2>
      <p className="mt-1.5 max-w-[40rem] text-muted-foreground">
        {t(filtered ? 'transport.trips.emptyFilteredText' : 'transport.trips.emptyAllText')}
      </p>
      <div className="mt-5 flex flex-wrap items-center gap-x-5 gap-y-3">
        <Link to={`/transport${newLoadSearch(search)}`} className="btn btn-primary">
          <span aria-hidden="true">+</span> {t('transport.trips.newLoad')}
        </Link>
        {filtered && (
          <Link to={TRIPS_PATH} className="btn-quiet">
            {t('transport.trips.clear')}
          </Link>
        )}
      </div>
    </div>
  );
}

function ListSkeleton() {
  return (
    <div className="mt-8 space-y-4" aria-hidden="true">
      <Skeleton className="h-5 w-48" />
      <Skeleton className="h-64 w-full rounded-[var(--radius-card)]" />
      <Skeleton className="h-64 w-full rounded-[var(--radius-card)]" />
    </div>
  );
}

/**
 * Курсове на превозвачи (/transport/trips): every trip still on the board, soonest first, narrowed
 * by from, to and a first day (?from=DE&to=BG&after=2026-12-20), or the trips that fit one of the
 * dealer's loads (?load=:id, what a load card's "N курса" opens). The dealer reveals a carrier's
 * contact on the card and they agree the rest by phone.
 */
export default function TransportTrips() {
  const { t } = useTranslation();
  const [params, setParams] = useSearchParams();
  const today = todayIso();
  const loadParam = params.get('load');
  const loadId = loadParam !== null && /^\d+$/.test(loadParam) ? Number(loadParam) : null;
  const byLoad = loadParam !== null;
  const search = useMemo(() => parseTripSearch(params, today), [params, today]);

  const loads = useTransportLoads();
  const openLoads = useMemo(
    () =>
      (loads.data ?? [])
        .filter((load) => loadStatus(load, today) === 'open')
        .sort((a, b) => a.pickupFrom.localeCompare(b.pickupFrom) || a.id - b.id),
    [loads.data, today],
  );
  const load = loadId === null ? undefined : loads.data?.find((item) => item.id === loadId);
  // Trip id → the dealer's open loads it fits: the tag on a card in the search.
  const fitting = useMemo(() => {
    const byTrip = new Map<number, TransportLoad[]>();
    for (const item of openLoads) {
      for (const tripId of item.matchingTripIds) byTrip.set(tripId, [...(byTrip.get(tripId) ?? []), item]);
    }
    return byTrip;
  }, [openLoads]);

  const searched = useTripSearch(search, !byLoad);
  const forLoad = useLoadTrips(loadId);
  const trips = byLoad ? forLoad : searched;

  // A link to a load that isn't the dealer's (deleted, someone else's, mistyped): say so, show every trip.
  const loadMissing = byLoad && (loadId === null || (loads.isSuccess && !load) || isNotFoundError(forLoad.error));
  useEffect(() => {
    if (!loadMissing) return;
    toast.error(t('transport.loadGone'));
    setParams({}, { replace: true });
  }, [loadMissing, setParams, t]);

  const setSearch = (next: TripSearch) => setParams(tripSearchParams(next), { replace: true });
  const list = trips.data ?? [];

  return (
    <DashboardLayout>
      <div className="page-enter mx-auto max-w-7xl">
        <TransportHeader intro={t('transport.trips.intro')} />

        {byLoad ? (
          load && <LoadBanner load={load} />
        ) : (
          <>
            <TripFilters search={search} today={today} onChange={setSearch} />
            {openLoads.length > 0 && <LoadShortcuts loads={openLoads} />}
          </>
        )}

        {loadMissing ? null : trips.isPending || (byLoad && loads.isPending) ? (
          <ListSkeleton />
        ) : trips.isError ? (
          <div className="card mt-8 flex flex-wrap items-center justify-between gap-4 p-5">
            <p className="font-medium">{t('transport.trips.loadFailed')}</p>
            <button type="button" className="btn-small" onClick={() => void trips.refetch()}>
              {t('transport.retry')}
            </button>
          </div>
        ) : list.length === 0 ? (
          <EmptyTrips search={search} load={load} today={today} />
        ) : (
          <section aria-busy={trips.isPlaceholderData} className="mt-8">
            <h2 className="sr-only">{t('transport.trips.tab')}</h2>
            <p className="text-sm text-muted-foreground" aria-live="polite">
              {trips.isPlaceholderData ? t('transport.trips.updating') : t('transport.trips.found', { count: list.length })}
            </p>
            <ul className={cn('mt-3 space-y-4 transition-opacity duration-normal ease-out', trips.isPlaceholderData && 'opacity-60')}>
              {list.map((trip) => (
                <li key={trip.id}>
                  <TripCard trip={trip} today={today} fits={byLoad ? undefined : fitting.get(trip.id)} />
                </li>
              ))}
            </ul>
            <p className="mt-6 max-w-[44rem] text-sm leading-relaxed text-muted-foreground">{t('transport.trips.note')}</p>
          </section>
        )}
      </div>
    </DashboardLayout>
  );
}
