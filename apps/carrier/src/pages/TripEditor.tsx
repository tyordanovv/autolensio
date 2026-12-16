import { useEffect, useId, useMemo, useRef, useState, type FormEvent } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { toast } from "sonner";
import { ConfirmDialog } from "@/components/ConfirmDialog";
import { FreeSpotsStepper } from "@/components/FreeSpotsStepper";
import { RouteEditor } from "@/components/RouteEditor";
import { RouteLine } from "@/components/RouteRail";
import { Sheet, SheetBody, SheetFooter } from "@/components/Sheet";
import { DateBlock, TripPrice } from "@/components/TripCard";
import { Truck } from "@/components/Truck";
import { Button, ButtonLink, Field, FormAlert, LoadError, QuietButton, QuietLink, Splash } from "@/components/ui";
import { ApiError, errorMessage, SessionExpiredError } from "@/lib/api";
import { cn } from "@/lib/cn";
import { addDaysIso, dateParts, formatDayShort, formatTripDate, isPast, isValidIsoDate, relativeDay, todayIso } from "@/lib/dates";
import { useI18n } from "@/lib/i18n";
import { loadModels, useLoads, type Load } from "@/lib/loads";
import { routeText, sortedStops, tripTitle } from "@/lib/route";
import {
  DEFAULT_CAPACITY,
  draftFromLoad,
  draftFromTrip,
  emptyDraft,
  hasErrors,
  isStopComplete,
  MAX_CAPACITY,
  toTripInput,
  validateTrip,
  type TripDraft,
} from "@/lib/tripDraft";
import { useDeleteTrip, usedCities, useSaveTrip, useTrips, type Trip } from "@/lib/trips";
import { usePageTitle } from "@/lib/usePageTitle";

/*
 * The trip editor, a panel over the trips list (see Trips, which renders it as a child route):
 * /trips/new                     a new trip
 * /trips/new?from=12             a copy of trip 12, a week on
 * /trips/new?from=12&reverse=1   trip 12's way back
 * /trips/new?load=40             a trip for load 40, from its pickup city to its delivery city
 * /trips/12                      edit trip 12 (read-only once it has left)
 * Closing the panel is going back to /trips.
 */
export default function TripEditor() {
  const { t } = useI18n();
  const { id } = useParams();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const trips = useTrips();
  const loads = useLoads();
  const today = todayIso();
  const close = () => navigate("/trips");
  const loadParam = params.get("load");

  const editing = id !== undefined;
  const eyebrow = editing ? t.editor.editEyebrow : t.editor.newEyebrow;
  const title = editing ? t.editor.editTitle : t.editor.newTitle;

  if (trips.isPending || trips.isError || (loadParam && loads.isPending)) {
    return (
      <Sheet eyebrow={eyebrow} title={title} onClose={close}>
        <SheetBody>
          {trips.isPending || (loadParam && loads.isPending) ? (
            <Splash />
          ) : (
            <LoadError message={t.trips.loadFailed} onRetry={() => void trips.refetch()} />
          )}
        </SheetBody>
      </Sheet>
    );
  }

  const findTrip = (value: string | null | undefined) =>
    value ? trips.data.find((trip) => String(trip.id) === value) : undefined;

  if (editing) {
    const trip = findTrip(id);
    if (!trip) {
      return (
        <Sheet eyebrow={eyebrow} title={title} onClose={close}>
          <SheetBody>
            <p className="text-[1.0625rem]" role="alert">
              {t.editor.notFound}
            </p>
            <QuietLink to="/trips" className="mt-4">
              {t.nav.home}
            </QuietLink>
          </SheetBody>
        </Sheet>
      );
    }
    if (isPast(trip.departureDate, today)) return <PastTrip key={`past-${trip.id}`} trip={trip} onClose={close} />;
    return <TripForm key={`edit-${trip.id}`} trip={trip} trips={trips.data} onClose={close} />;
  }

  const source = findTrip(params.get("from"));
  const reverse = params.get("reverse") === "1";
  const fromLoad = loadParam ? loads.data?.find((load) => String(load.id) === loadParam) : undefined;
  return (
    <TripForm
      key={`new-${source?.id ?? ""}-${reverse}-${fromLoad?.id ?? ""}`}
      source={source}
      reverse={reverse}
      fromLoad={source ? undefined : fromLoad}
      trips={trips.data}
      onClose={close}
    />
  );
}

/** Delete with a confirmation; on success back to the list. */
function useDeleteFlow(trip: Trip) {
  const { t } = useI18n();
  const navigate = useNavigate();
  const remove = useDeleteTrip();
  const [confirming, setConfirming] = useState(false);

  const dialog = (
    <ConfirmDialog
      open={confirming}
      title={t.editor.deleteTitle}
      text={t.editor.deleteText}
      confirmLabel={t.editor.deleteConfirm}
      busy={remove.isPending}
      onClose={() => setConfirming(false)}
      onConfirm={() =>
        remove.mutate(trip.id, {
          onSuccess: () => {
            setConfirming(false);
            toast(t.editor.deleted);
            navigate("/trips", { replace: true });
          },
          onError: (error) => {
            setConfirming(false);
            if (!(error instanceof SessionExpiredError)) toast.error(errorMessage(error, t));
          },
        })
      }
    />
  );
  return { open: () => setConfirming(true), dialog };
}

function PastTrip({ trip, onClose }: { trip: Trip; onClose: () => void }) {
  const { t, locale } = useI18n();
  const stops = sortedStops(trip);
  const deletion = useDeleteFlow(trip);
  usePageTitle(formatTripDate(trip.departureDate, locale));

  return (
    <Sheet eyebrow={t.editor.pastEyebrow} title={tripTitle(trip)} onClose={onClose}>
      <SheetBody>
        <FormAlert tone="info">{t.editor.pastNotice}</FormAlert>
        <div className="mt-5 flex items-start gap-3.5">
          <DateBlock iso={trip.departureDate} />
          <div className="min-w-0 pt-0.5">
            <p className="font-display text-[1.1875rem] font-semibold leading-tight">{routeText(stops)}</p>
            <p className="mt-1 text-sm text-muted-foreground">
              {t.trips.departed(formatDayShort(trip.departureDate, locale))} · {t.trips.freeSpotsCount(trip.freeSpots)}
            </p>
          </div>
        </div>
        <RouteLine stops={stops} className="mt-6" />
        <TripPrice trip={trip} className="mt-5" />
        <div className="mt-8 border-t border-border pt-3">
          <QuietButton danger onClick={deletion.open}>
            {t.editor.delete}
          </QuietButton>
        </div>
        {deletion.dialog}
      </SheetBody>
      <SheetFooter>
        <ButtonLink to={`/trips/new?from=${trip.id}&reverse=1`} variant="secondary">
          {t.editor.returnTrip}
        </ButtonLink>
        <ButtonLink to={`/trips/new?from=${trip.id}`}>{t.editor.copy}</ButtonLink>
      </SheetFooter>
    </Sheet>
  );
}

const STRIP_DAYS = 21;

/**
 * The next three weeks as a row of tear-off days, today first; weekends shaded. Most trips leave
 * within that window, so one tap sets the date; anything later goes through "Друга дата".
 */
function DayStrip({
  value,
  today,
  onChange,
  labelledBy,
}: {
  value: string;
  today: string;
  onChange: (iso: string) => void;
  labelledBy: string;
}) {
  const { t, locale } = useI18n();
  const ref = useRef<HTMLDivElement>(null);
  const days = useMemo(() => Array.from({ length: STRIP_DAYS }, (_, i) => addDaysIso(today, i)), [today]);

  useEffect(() => {
    // An edited or copied trip opens with its day in view.
    ref.current?.querySelector('[aria-pressed="true"]')?.scrollIntoView({ block: "nearest", inline: "center" });
  }, []);

  return (
    <div
      ref={ref}
      role="group"
      aria-labelledby={labelledBy}
      className="-mx-5 flex gap-1.5 overflow-x-auto px-5 pb-2 pt-0.5 [scrollbar-width:thin] sm:-mx-6 sm:px-6"
    >
      {days.map((iso, i) => {
        const parts = dateParts(iso, locale);
        const weekday = new Date(`${iso}T00:00:00Z`).getUTCDay();
        return (
          <button
            key={iso}
            type="button"
            aria-pressed={value === iso}
            aria-label={formatTripDate(iso, locale)}
            onClick={() => onChange(iso)}
            className={cn("day-chip", (weekday === 0 || weekday === 6) && "is-weekend")}
          >
            <span className="text-[0.6875rem] leading-none">{i === 0 ? t.editor.today : parts.weekday}</span>
            <span className="figure text-[1.25rem]">{parts.day}</span>
            <span className="text-[0.6875rem] leading-none">{parts.month}</span>
          </button>
        );
      })}
    </div>
  );
}

/** The size of the transporter on the carrier's latest trip: a new trip usually goes on the same truck. */
function usualCapacity(trips: readonly Trip[]): number {
  const latest = [...trips].sort((a, b) => b.createdAt.localeCompare(a.createdAt))[0];
  return latest?.capacity ?? DEFAULT_CAPACITY;
}

function TripForm({
  trip,
  source,
  reverse = false,
  fromLoad,
  trips,
  onClose,
}: {
  trip?: Trip;
  source?: Trip;
  reverse?: boolean;
  fromLoad?: Load;
  trips: Trip[];
  onClose: () => void;
}) {
  const { t, locale } = useI18n();
  const navigate = useNavigate();
  const save = useSaveTrip();
  const today = todayIso();
  const editing = trip !== undefined;
  const from = trip ?? source;
  usePageTitle(editing ? t.editor.editTitle : t.editor.newTitle);

  const [draft, setDraft] = useState<TripDraft>(() =>
    trip
      ? draftFromTrip(trip, "edit", today, locale)
      : source
        ? draftFromTrip(source, reverse ? "return" : "copy", today, locale)
        : fromLoad
          ? draftFromLoad(fromLoad, today, usualCapacity(trips))
          : { ...emptyDraft(), capacity: usualCapacity(trips) },
  );
  // An empty price already means "по договаряне"; the switch says so out loud and keeps it empty.
  const [negotiable, setNegotiable] = useState(from !== undefined && from.pricePerCar === null);
  // Errors show once a save was tried, then follow every edit live.
  const [submitted, setSubmitted] = useState(false);
  const [focusRequest, setFocusRequest] = useState<{ key: string; seq: number } | null>(null);
  const [serverProblem, setServerProblem] = useState<string | null>(null);
  const [serverDateError, setServerDateError] = useState(false);
  const dateRef = useRef<HTMLInputElement>(null);
  const priceRef = useRef<HTMLInputElement>(null);
  const spotsHintId = useId();
  const capacityHintId = useId();
  const dateLabelId = useId();
  const dateInputId = useId();
  const dateErrorId = useId();
  const cities = useMemo(() => usedCities(trips), [trips]);

  const errors = validateTrip(draft, today);
  const shown = submitted ? errors : { stops: {} };
  const dateError = shown.departureDate ?? (serverDateError ? "errorDatePast" : undefined);
  const patch = (change: Partial<TripDraft>) => setDraft((d) => ({ ...d, ...change }));

  const validDate = isValidIsoDate(draft.departureDate) && !isPast(draft.departureDate, today);
  const chosenDate = validDate
    ? [formatTripDate(draft.departureDate, locale), relativeDay(draft.departureDate, today, t.trips)].filter(Boolean).join(" · ")
    : undefined;
  const completeStops = draft.stops.filter(isStopComplete);
  const summary =
    completeStops.length >= 2 || validDate
      ? [completeStops.length >= 2 ? routeText(completeStops) : null, validDate ? formatDayShort(draft.departureDate, locale) : null]
          .filter(Boolean)
          .join(" · ")
      : t.editor.summaryEmpty;

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    setSubmitted(true);
    setServerProblem(null);
    setServerDateError(false);
    if (hasErrors(errors)) {
      const firstStop = draft.stops.find((s) => errors.stops[s.key]);
      if (firstStop) setFocusRequest({ key: firstStop.key, seq: Date.now() });
      else if (errors.departureDate) dateRef.current?.focus();
      else if (errors.price) priceRef.current?.focus();
      return;
    }
    save.mutate(
      { id: trip?.id, input: toTripInput(draft) },
      {
        onSuccess: (saved) => {
          toast.success(editing ? t.editor.updated : t.editor.created);
          navigate("/trips", { state: { highlight: saved.id } });
        },
        onError: (error) => {
          if (error instanceof SessionExpiredError) return;
          if (error instanceof ApiError && error.fieldErrors.departureDate) {
            // The phone's clock and the server's disagree about today.
            setServerDateError(true);
            dateRef.current?.focus();
          } else setServerProblem(errorMessage(error, t));
        },
      },
    );
  };

  const section = "border-t border-border pt-6";

  return (
    <Sheet
      eyebrow={editing ? t.editor.editEyebrow : t.editor.newEyebrow}
      title={editing ? t.editor.editTitle : t.editor.newTitle}
      onClose={onClose}
    >
      <form noValidate onSubmit={onSubmit} className="flex min-h-0 flex-1 flex-col">
        <SheetBody>
          <div className="space-y-6">
            {!editing && (
              <p className="text-[0.9375rem] text-muted-foreground">
                {fromLoad ? t.editor.fromLoad(loadModels(fromLoad)) : t.editor.newIntro}
              </p>
            )}

            <section aria-labelledby="route-heading">
              <h3 id="route-heading" className="text-[1.25rem]">
                {t.editor.route}
              </h3>
              <p className="field-hint mt-1">{t.editor.routeHint}</p>
              <div className="mt-4">
                <RouteEditor
                  stops={draft.stops}
                  onChange={(stops) => patch({ stops })}
                  errors={shown.stops}
                  usedCities={cities}
                  focusRequest={focusRequest}
                />
              </div>
            </section>

            <section aria-labelledby={dateLabelId} className={section}>
              <h3 id={dateLabelId} className="mb-3 text-[1.25rem]">
                {t.editor.date}
              </h3>
              <DayStrip
                value={draft.departureDate}
                today={today}
                onChange={(departureDate) => patch({ departureDate })}
                labelledBy={dateLabelId}
              />
              <div className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-1.5">
                <label htmlFor={dateInputId} className="text-[0.9375rem] text-muted-foreground">
                  {t.editor.otherDate}
                </label>
                <input
                  id={dateInputId}
                  ref={dateRef}
                  type="date"
                  min={today}
                  value={draft.departureDate}
                  onChange={(event) => patch({ departureDate: event.target.value })}
                  aria-invalid={dateError ? true : undefined}
                  aria-describedby={dateError ? dateErrorId : undefined}
                  className="input h-11 w-auto min-w-[11rem] [&::-webkit-date-and-time-value]:text-left"
                />
              </div>
              {dateError && (
                <p id={dateErrorId} className="field-error">
                  {t.editor[dateError]}
                </p>
              )}
              {chosenDate && <p className="field-hint">{chosenDate}</p>}
            </section>

            <section className={section}>
              <div className="flex items-center justify-between gap-4">
                <div className="min-w-0">
                  <h3 className="text-[1.25rem]">{t.editor.spots}</h3>
                  <p id={spotsHintId} className="field-hint mt-0.5">
                    {t.editor.spotsHint}
                  </p>
                </div>
                <FreeSpotsStepper
                  value={draft.freeSpots}
                  onChange={(freeSpots) => patch({ freeSpots })}
                  label={t.editor.spots}
                  describedBy={spotsHintId}
                  max={draft.capacity}
                />
              </div>
              <div className="mt-4 rounded-control bg-muted px-4 py-3">
                <Truck free={draft.freeSpots} capacity={draft.capacity} className="mx-auto max-w-[19rem]" />
              </div>
              <div className="mt-4 flex items-center justify-between gap-4">
                <div className="min-w-0">
                  <h4 className="font-display text-[1.0625rem] font-semibold leading-tight">{t.editor.capacity}</h4>
                  <p id={capacityHintId} className="field-hint mt-0.5">
                    {t.editor.capacityHint}
                  </p>
                </div>
                <FreeSpotsStepper
                  value={draft.capacity}
                  // A smaller truck can't keep more free spots than it has places.
                  onChange={(capacity) => patch({ capacity, freeSpots: Math.min(draft.freeSpots, capacity) })}
                  label={t.editor.capacity}
                  describedBy={capacityHintId}
                  min={1}
                  max={MAX_CAPACITY}
                  decreaseLabel={t.editor.capacityDecrease}
                  increaseLabel={t.editor.capacityIncrease}
                />
              </div>
            </section>

            <div className={section}>
              <Field
                label={t.editor.price}
                optional
                hint={t.editor.priceHint}
                error={shown.price ? t.editor[shown.price] : undefined}
              >
                {(control) => (
                  <div className="flex flex-wrap items-center gap-x-5 gap-y-3">
                    <span className="relative block w-[10rem]">
                      <input
                        {...control}
                        ref={priceRef}
                        inputMode="decimal"
                        autoComplete="off"
                        value={draft.price}
                        disabled={negotiable}
                        onChange={(event) => patch({ price: event.target.value })}
                        className="input pr-10"
                      />
                      <span
                        aria-hidden="true"
                        className="pointer-events-none absolute right-4 top-1/2 -translate-y-1/2 text-muted-foreground"
                      >
                        €
                      </span>
                    </span>
                    <label className="flex cursor-pointer items-center gap-2.5 text-[0.9375rem]">
                      <input
                        type="checkbox"
                        role="switch"
                        className="switch"
                        checked={negotiable}
                        onChange={(event) => {
                          setNegotiable(event.target.checked);
                          if (event.target.checked) patch({ price: "" });
                          else requestAnimationFrame(() => priceRef.current?.focus());
                        }}
                      />
                      {t.editor.negotiable}
                    </label>
                  </div>
                )}
              </Field>
            </div>

            {trip && <TripActions trip={trip} />}
          </div>
        </SheetBody>

        <SheetFooter>
          {serverProblem && (
            <div className="w-full">
              <FormAlert>{serverProblem}</FormAlert>
            </div>
          )}
          <p className="min-w-0 flex-1 truncate text-sm text-muted-foreground">{summary}</p>
          <Button
            type="submit"
            className="w-full sm:w-auto"
            loading={save.isPending}
            loadingText={editing ? t.editor.saving : t.editor.publishing}
          >
            {editing ? t.editor.save : t.editor.publish(draft.freeSpots)}
          </Button>
        </SheetFooter>
      </form>
    </Sheet>
  );
}

function TripActions({ trip }: { trip: Trip }) {
  const { t } = useI18n();
  const deletion = useDeleteFlow(trip);
  return (
    <div className="border-t border-border pt-3">
      <div className="flex flex-wrap gap-x-6">
        <Link to={`/trips/new?from=${trip.id}`} className="btn-quiet">
          {t.editor.copy}
        </Link>
        <Link to={`/trips/new?from=${trip.id}&reverse=1`} className="btn-quiet">
          {t.editor.returnTrip}
        </Link>
        <QuietButton danger onClick={deletion.open}>
          {t.editor.delete}
        </QuietButton>
      </div>
      {deletion.dialog}
    </div>
  );
}
