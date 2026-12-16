import { useMemo, useState, type ReactNode } from "react";
import { useLocation, useNavigate, useSearchParams } from "react-router-dom";
import { LoadSheet } from "@/components/LoadSheet";
import { LoadsMap } from "@/components/LoadsMap";
import { Button, ButtonLink, LoadError, Splash } from "@/components/ui";
import { cn } from "@/lib/cn";
import { countryName } from "@/lib/countries";
import { formatDayRange, formatDayShort, isPast, todayIso } from "@/lib/dates";
import { useI18n } from "@/lib/i18n";
import {
  applyFilters,
  DEFAULT_FILTERS,
  directions,
  hasNarrowing,
  isNew,
  readFilters,
  writeFilters,
  type LoadFilters,
  type LoadSort,
} from "@/lib/loadFilters";
import { isOnMyRoutes, loadModels, notDrivableCount, useLoads, type Load } from "@/lib/loads";
import { formatPrice } from "@/lib/price";
import { tripTitle } from "@/lib/route";
import { useTrips, type Trip } from "@/lib/trips";
import { useLoadAge } from "@/lib/useLoadAge";
import { usePageTitle } from "@/lib/usePageTitle";

/** Upcoming, active and with a free spot: the trips a load can still fit. */
const isOpenTrip = (trip: Trip, today: string) => trip.active && trip.freeSpots > 0 && !isPast(trip.departureDate, today);

function CountryCode({ code }: { code: string }) {
  const { lang } = useI18n();
  return (
    <abbr title={countryName(code, lang)} className="font-display text-[0.75rem] font-semibold text-muted-foreground no-underline">
      {code}
    </abbr>
  );
}

/** One load as a row of the board: who and what, the way it goes, the price. The car opens it. */
function LoadRow({
  load,
  trip,
  active,
  onPoint,
  onOpen,
}: {
  load: Load;
  /** The soonest of the carrier's trips it fits. */
  trip: Trip | undefined;
  active: boolean;
  onPoint: (id: number | null) => void;
  onOpen: (id: number) => void;
}) {
  const { t, locale } = useI18n();
  const age = useLoadAge();
  // One model: its year and how many. Several: the models are the title, and the meta says how many cars in all.
  const year = load.cars.length === 1 ? load.cars[0].year : null;
  const meta = [year, load.carCount > 1 ? t.loads.cars(load.carCount) : null].filter(Boolean).join(" · ");
  const mine = isOnMyRoutes(load);
  // Cars that don't run need a winch: a carrier must see that before calling.
  const notDrivable = notDrivableCount(load);

  return (
    <article
      className={cn(
        "relative grid gap-x-5 gap-y-2.5 px-4 py-3.5 transition-colors duration-fast ease-out sm:px-5 md:grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)_6.5rem]",
        "before:absolute before:inset-y-0 before:left-0 before:w-[3px] before:bg-primary before:opacity-0 before:transition-opacity",
        active ? "bg-primary-soft/60 before:opacity-100" : "hover:bg-muted/50",
      )}
      onMouseEnter={() => onPoint(load.id)}
      onMouseLeave={() => onPoint(null)}
    >
      <div className="min-w-0">
        <p className="flex min-w-0 items-center gap-1.5 text-sm">
          <span className="tag tag-plain shrink-0">{t.loads.dealerTag}</span>
          <span className="truncate font-semibold">{load.dealerName}</span>
          {isNew(load) && <span className="tag tag-blue shrink-0">{t.loads.newTag}</span>}
          {notDrivable > 0 && <span className="tag tag-ink shrink-0">{t.loads.notDrivable(notDrivable, load.carCount)}</span>}
        </p>
        <h3 className="mt-1.5 truncate text-[1.0625rem] leading-tight">
          <button
            type="button"
            onClick={() => onOpen(load.id)}
            onFocus={() => onPoint(load.id)}
            onBlur={() => onPoint(null)}
            className="rounded-[0.25rem] text-left decoration-primary/40 underline-offset-4 after:absolute after:inset-0 hover:underline"
          >
            {loadModels(load)}
          </button>
          {meta && <span className="font-sans text-sm font-normal text-muted-foreground"> · {meta}</span>}
        </h3>
      </div>

      <div className="min-w-0">
        <p className="flex min-w-0 items-center gap-2 text-[0.9375rem] font-semibold leading-tight">
          <span className="min-w-0 truncate">
            {load.fromCity} <CountryCode code={load.fromCountry} />
          </span>
          <span aria-hidden="true" className="relative flex h-2 min-w-6 flex-1 items-center">
            <span className="h-2 w-2 shrink-0 rounded-full bg-primary" />
            <span className="h-0 flex-1 border-t border-dashed border-input" />
            <span className="h-0 w-0 border-y-[4px] border-l-[6px] border-y-transparent border-l-input" />
          </span>
          <span className="min-w-0 truncate">
            {load.toCity} <CountryCode code={load.toCountry} />
          </span>
        </p>
        <p className="mt-1.5 truncate text-[0.8125rem] leading-tight">
          {mine && trip ? (
            <span className="font-semibold text-primary">
              <span aria-hidden="true">● </span>
              {t.loads.onTripShort(formatDayShort(trip.departureDate, locale))}
            </span>
          ) : (
            <span className="text-muted-foreground">{t.loads.offRoute}</span>
          )}
          <span className="text-muted-foreground"> · {t.loads.pickupShort(formatDayRange(load.pickupFrom, load.pickupTo, locale))}</span>
        </p>
      </div>

      <div className="flex items-baseline gap-2 md:block md:text-right">
        {load.pricePerCar === null ? (
          <p className="font-display text-[1.0625rem] font-semibold leading-tight">{t.loads.noPrice}</p>
        ) : (
          <p className="figure text-[1.375rem]">{formatPrice(load.pricePerCar, locale)}</p>
        )}
        <p className="text-[0.8125rem] text-muted-foreground md:mt-1">
          {load.pricePerCar === null ? age(load) : load.carCount > 1 ? t.trips.perCar : t.loads.offers}
        </p>
      </div>
    </article>
  );
}

/** "По курсовете ми N" / "Всички N", the demo's tabs. */
function ScopeSwitch({ value, counts, onChange }: { value: LoadFilters["scope"]; counts: { routes: number; all: number }; onChange: (scope: LoadFilters["scope"]) => void }) {
  const { t } = useI18n();
  return (
    <div role="group" aria-label={t.loads.scopeLabel} className="segmented mt-0">
      {(["routes", "all"] as const).map((scope) => (
        <button key={scope} type="button" aria-pressed={value === scope} onClick={() => onChange(scope)}>
          {scope === "routes" ? t.loads.scopeRoutes : t.loads.scopeAll}
          <span className="segmented-count">{counts[scope]}</span>
        </button>
      ))}
    </div>
  );
}

function Select({ label, value, onChange, children, className }: { label: string; value: string; onChange: (value: string) => void; children: ReactNode; className?: string }) {
  return (
    <label className={cn("flex min-w-0 flex-col gap-1", className)}>
      <span className="text-[0.8125rem] text-muted-foreground">{label}</span>
      <span className="select-wrap">
        <select value={value} onChange={(event) => onChange(event.target.value)} className="input h-10 w-full sm:min-w-[9rem]">
          {children}
        </select>
      </span>
    </label>
  );
}

/** "Направления, брой коли": country pairs by cars wanted, the part on the carrier's trips in blue. */
function Directions({ loads }: { loads: readonly Load[] }) {
  const { t, lang } = useI18n();
  const rows = directions(loads);
  const max = rows[0]?.cars ?? 1;
  return (
    <div className="px-5 pb-5 pt-4">
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
        <h3 className="font-display text-[0.9375rem] font-semibold text-band-muted">{t.loads.directionsTitle}</h3>
        <p className="flex items-center gap-3 text-[0.75rem] text-band-muted">
          <span className="flex items-center gap-1.5">
            <span aria-hidden="true" className="h-1.5 w-3 rounded-full bg-band-signal" />
            {t.loads.mapLegendOnRoute}
          </span>
          <span className="flex items-center gap-1.5">
            <span aria-hidden="true" className="h-1.5 w-3 rounded-full bg-band-foreground/35" />
            {t.loads.mapLegendOther}
          </span>
        </p>
      </div>
      {rows.length === 0 ? (
        <p className="mt-3 text-sm text-band-muted">{t.loads.directionsEmpty}</p>
      ) : (
        <ul className="mt-3 space-y-3">
          {rows.map((row) => (
            <li key={`${row.from}-${row.to}`}>
              <p className="flex items-baseline justify-between gap-3 text-[0.875rem]">
                <span className="truncate">
                  {countryName(row.from, lang)} → {countryName(row.to, lang)}
                </span>
                <span className="figure text-[1rem]">{row.cars}</span>
              </p>
              <span aria-hidden="true" className="mt-1.5 flex h-1.5 overflow-hidden rounded-full bg-band-foreground/10">
                <span className="bg-band-signal" style={{ width: `${(row.onRoute / max) * 100}%` }} />
                <span className="bg-band-foreground/35" style={{ width: `${((row.cars - row.onRoute) / max) * 100}%` }} />
              </span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function EmptyCard({ title, text, children }: { title: string; text: string; children?: ReactNode }) {
  return (
    <div className="card p-5 sm:p-6">
      <h2 className="text-[1.375rem]">{title}</h2>
      <p className="mt-1.5 max-w-[36rem] text-muted-foreground">{text}</p>
      {children && <div className="mt-6 flex flex-wrap gap-3">{children}</div>}
    </div>
  );
}

/**
 * Заявки за превоз: every open load from dealers, the ones that fit the carrier's own trips first
 * ("По курсовете ми", the default) and all of them a tap away ("Всички"). Search, order and filters
 * live in the address (lib/loadFilters.ts); a trip card links here with ?trip=:id. Beside the list
 * on wide screens, the map and the busiest directions; a row opens the load in the side panel
 * (?load=:id), where the contact is revealed.
 */
export default function Loads() {
  const { t, lang, locale } = useI18n();
  usePageTitle(t.loads.title);
  const loads = useLoads();
  const trips = useTrips();
  const [params, setParams] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();
  const [pointed, setPointed] = useState<number | null>(null);
  const today = todayIso();

  const filters = readFilters(params);
  const all = useMemo(() => loads.data ?? [], [loads.data]);
  const tripsById = useMemo(() => new Map((trips.data ?? []).map((trip) => [trip.id, trip])), [trips.data]);
  const openTrips = useMemo(() => (trips.data ?? []).filter((trip) => isOpenTrip(trip, today)), [trips.data, today]);
  const onRouteCount = all.filter(isOnMyRoutes).length;
  const shown = useMemo(
    () => applyFilters(all, filters, (code) => [countryName(code, "bg"), countryName(code, "en")]),
    // readFilters builds a new object each render; its string form is the real dependency.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [all, params.toString()],
  );

  const update = (patch: Partial<LoadFilters>) => setParams(writeFilters({ ...filters, ...patch }, params), { replace: true });
  const openId = Number(params.get("load")) || null;
  const openLoad = (id: number) => {
    const next = new URLSearchParams(params);
    next.set("load", String(id));
    setParams(next, { state: { openedHere: true } });
  };
  const closeLoad = () => {
    if ((location.state as { openedHere?: boolean } | null)?.openedHere) navigate(-1);
    else {
      const next = new URLSearchParams(params);
      next.delete("load");
      setParams(next, { replace: true });
    }
  };

  // The countries loads actually start and end in, for the two country filters.
  const countries = (pick: (load: Load) => string) =>
    [...new Set(all.map(pick))].sort((a, b) => countryName(a, lang).localeCompare(countryName(b, lang), lang));
  const tripOptions = filters.trip !== null && !openTrips.some((trip) => trip.id === filters.trip) && tripsById.get(filters.trip)
    ? [...openTrips, tripsById.get(filters.trip)!]
    : openTrips;

  // With one trip chosen, the map draws only that one.
  const mapTrips = filters.trip !== null ? tripOptions.filter((trip) => trip.id === filters.trip) : openTrips;

  const sorts: { value: LoadSort; label: string }[] = [
    { value: "newest", label: t.loads.sortNewest },
    { value: "price", label: t.loads.sortPrice },
    { value: "pickup", label: t.loads.sortPickup },
  ];

  let body: ReactNode;
  if (loads.isPending) body = <Splash />;
  else if (loads.isError) body = <LoadError message={t.loads.loadFailed} onRetry={() => void loads.refetch()} />;
  else if (shown.length > 0)
    body = (
      <div className="card overflow-hidden">
        <div
          aria-hidden="true"
          className="hidden grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)_6.5rem] gap-x-5 border-b border-border bg-muted/60 px-5 py-2 text-[0.8125rem] text-muted-foreground md:grid"
        >
          <span>{t.loads.colDealer}</span>
          <span>{t.loads.colRoute}</span>
          <span className="text-right">{t.loads.colPrice}</span>
        </div>
        <ul className="divide-y divide-border">
          {shown.map((load) => (
            <li key={load.id}>
              <LoadRow
                load={load}
                trip={tripsById.get(load.matchingTripIds[0])}
                active={pointed === load.id || openId === load.id}
                onPoint={setPointed}
                onOpen={openLoad}
              />
            </li>
          ))}
        </ul>
      </div>
    );
  else if (hasNarrowing(filters))
    body = (
      <EmptyCard title={t.loads.noResults} text={filters.trip !== null ? t.loads.tripEmpty : t.loads.noResultsText}>
        <Button variant="secondary" onClick={() => update({ ...DEFAULT_FILTERS, scope: filters.scope, sort: filters.sort })}>
          {t.loads.clearFilters}
        </Button>
      </EmptyCard>
    );
  else if (filters.scope === "all") body = <EmptyCard title={t.loads.emptyAllTitle} text={t.loads.emptyAllText} />;
  else {
    const seeAll = all.length > 0 && (
      <Button variant="secondary" onClick={() => update({ scope: "all" })}>
        {t.loads.seeAll(all.length)}
      </Button>
    );
    body =
      trips.data && openTrips.length === 0 ? (
        <EmptyCard title={t.loads.noTripsTitle} text={t.loads.noTripsText}>
          <ButtonLink to="/trips/new">
            <span aria-hidden="true">+</span> {t.nav.newTrip}
          </ButtonLink>
          {seeAll}
        </EmptyCard>
      ) : (
        <EmptyCard title={t.loads.emptyTitle} text={t.loads.emptyText}>
          {seeAll}
        </EmptyCard>
      );
  }

  return (
    <div className="page-enter">
      <header className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4">
        <div className="max-w-[40rem]">
          <p className="text-sm text-muted-foreground">{t.loads.eyebrow}</p>
          <h1 className="page-title mt-1">{t.loads.title}</h1>
          <p className="mt-2 text-[0.9375rem] leading-relaxed text-muted-foreground">{t.loads.intro(onRouteCount)}</p>
        </div>
        <ButtonLink to="/trips/new" variant="secondary" className="hidden md:inline-flex">
          <span aria-hidden="true">+</span> {t.nav.newTrip}
        </ButtonLink>
      </header>

      <div className="mt-7 flex flex-wrap items-center justify-between gap-3">
        <ScopeSwitch value={filters.scope} counts={{ routes: onRouteCount, all: all.length }} onChange={(scope) => update({ scope, trip: null })} />
        <div className="flex w-full flex-wrap gap-2 sm:w-auto">
          <label className="min-w-0 flex-1 sm:w-64 sm:flex-none">
            <span className="sr-only">{t.loads.search}</span>
            <input
              type="search"
              value={filters.q}
              onChange={(event) => update({ q: event.target.value })}
              placeholder={t.loads.searchPlaceholder}
              className="input h-10 w-full"
            />
          </label>
          <label className="shrink-0">
            <span className="sr-only">{t.loads.sortLabel}</span>
            <span className="select-wrap">
              <select value={filters.sort} onChange={(event) => update({ sort: event.target.value as LoadSort })} className="input h-10 w-auto">
                {sorts.map((sort) => (
                  <option key={sort.value} value={sort.value}>
                    {sort.label}
                  </option>
                ))}
              </select>
            </span>
          </label>
        </div>
      </div>

      {/* Phones: the trip across, the two countries side by side. Wider: one row. */}
      <div className="mt-4 grid grid-cols-2 items-end gap-3 sm:flex sm:flex-wrap">
        <Select
          label={t.loads.filterTrip}
          value={filters.trip === null ? "" : String(filters.trip)}
          onChange={(value) => update({ trip: value ? Number(value) : null })}
          className="col-span-2 sm:w-auto sm:max-w-[18rem]"
        >
          <option value="">{t.loads.anyTrip}</option>
          {tripOptions.map((trip) => (
            <option key={trip.id} value={trip.id}>
              {tripTitle(trip)}, {formatDayShort(trip.departureDate, locale)}
            </option>
          ))}
        </Select>
        <Select label={t.loads.filterFrom} value={filters.from ?? ""} onChange={(value) => update({ from: value || null })}>
          <option value="">{t.loads.anyCountry}</option>
          {countries((load) => load.fromCountry).map((code) => (
            <option key={code} value={code}>
              {countryName(code, lang)}
            </option>
          ))}
        </Select>
        <Select label={t.loads.filterTo} value={filters.to ?? ""} onChange={(value) => update({ to: value || null })}>
          <option value="">{t.loads.anyCountry}</option>
          {countries((load) => load.toCountry).map((code) => (
            <option key={code} value={code}>
              {countryName(code, lang)}
            </option>
          ))}
        </Select>
        <div className="col-span-2 flex flex-wrap items-center gap-3 sm:contents">
          <button type="button" className="chip h-10" aria-pressed={filters.priced} onClick={() => update({ priced: !filters.priced })}>
            {t.loads.pricedOnly}
          </button>
          {hasNarrowing(filters) && (
            <button
              type="button"
              className="btn-quiet h-10 min-h-0 text-[0.9375rem]"
              onClick={() => update({ ...DEFAULT_FILTERS, scope: filters.scope, sort: filters.sort })}
            >
              {t.loads.clearFilters}
            </button>
          )}
          <p aria-live="polite" className="ml-auto self-center text-sm text-muted-foreground">
            {loads.data ? t.loads.shown(shown.length) : null}
          </p>
        </div>
      </div>

      <div className="mt-5 grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_23rem] xl:grid-cols-[minmax(0,1fr)_27rem]">
        <section aria-label={t.loads.title}>{body}</section>

        <aside className="sticky top-6 hidden overflow-hidden rounded-card bg-band text-band-foreground lg:block">
          <div className="px-5 pt-4">
            <h2 className="text-[1.25rem]">{t.loads.mapTitle}</h2>
            <p className="mt-0.5 text-[0.8125rem] text-band-muted">{t.loads.mapHint}</p>
          </div>
          <LoadsMap
            className="mt-1"
            trips={mapTrips}
            loads={shown}
            activeId={pointed}
            onHover={setPointed}
            onSelect={openLoad}
          />
          <div className="flex items-center gap-4 px-5 pb-3 text-[0.75rem] text-band-muted">
            <span className="flex items-center gap-1.5">
              <span aria-hidden="true" className="h-0.5 w-4 rounded-full bg-band-signal" />
              {t.loads.mapLegendTrip}
            </span>
            <span className="flex items-center gap-1.5">
              <span aria-hidden="true" className="h-2 w-2 rounded-full bg-band-signal" />
              {t.loads.mapLegendOnRoute}
            </span>
            <span className="flex items-center gap-1.5">
              <span aria-hidden="true" className="h-2 w-2 rounded-full bg-band-muted/70" />
              {t.loads.mapLegendOther}
            </span>
          </div>
          <div className="border-t border-band-foreground/10">
            <Directions loads={all} />
          </div>
        </aside>
      </div>

      {openId !== null && !loads.isPending && (
        <LoadSheet load={all.find((load) => load.id === openId)} tripsById={tripsById} onClose={closeLoad} />
      )}
    </div>
  );
}
