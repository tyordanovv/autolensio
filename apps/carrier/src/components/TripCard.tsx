import { useEffect, useId, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { errorMessage, SessionExpiredError } from "@/lib/api";
import { cn } from "@/lib/cn";
import { dateParts, formatDayShort, relativeDay } from "@/lib/dates";
import { useI18n } from "@/lib/i18n";
import { formatPrice } from "@/lib/price";
import { routeText, sortedStops, tripTitle } from "@/lib/route";
import { setFreeSpots, useDeleteTrip, useSetTripActive, type Trip } from "@/lib/trips";
import { ConfirmDialog } from "./ConfirmDialog";
import { FreeSpotsStepper } from "./FreeSpotsStepper";
import { RouteLine } from "./RouteRail";
import { Truck } from "./Truck";
import { QuietButton } from "./ui";

/** Weekday, day and month stacked, like a tear-off calendar: the column the eye runs down. */
export function DateBlock({ iso, muted = false }: { iso: string; muted?: boolean }) {
  const { locale } = useI18n();
  const { weekday, day, month } = dateParts(iso, locale);
  return (
    <div aria-hidden="true" className={cn("w-10 shrink-0 text-center leading-none", muted && "opacity-60")}>
      <span className="block text-[0.6875rem] text-muted-foreground">{weekday}</span>
      <span className="figure mt-1 block text-[1.625rem]">{day}</span>
      <span className="mt-1 block text-[0.6875rem] text-muted-foreground">{month}</span>
    </div>
  );
}

export function TripPrice({ trip, className }: { trip: Trip; className?: string }) {
  const { t, locale } = useI18n();
  if (trip.pricePerCar === null) {
    return <p className={cn("font-display text-[1.0625rem] font-semibold", className)}>{t.trips.priceNegotiable}</p>;
  }
  return (
    <p className={cn("flex items-baseline gap-1.5", className)}>
      <span className="figure text-[1.1875rem]">{formatPrice(trip.pricePerCar, locale)}</span>
      <span className="text-sm text-muted-foreground">{t.trips.perCar}</span>
    </p>
  );
}

/** The card's "Активен" switch: pausing takes the trip off the board without touching anything else. */
function ActiveSwitch({ trip, describedBy, className }: { trip: Trip; describedBy: string; className?: string }) {
  const { t } = useI18n();
  const setActive = useSetTripActive();
  return (
    <label className={cn("flex cursor-pointer items-center gap-2.5 text-[0.9375rem] font-medium", className)}>
      <input
        type="checkbox"
        role="switch"
        className="switch"
        checked={trip.active}
        aria-describedby={describedBy}
        onChange={(event) => {
          const active = event.target.checked;
          setActive.mutate(
            { id: trip.id, active },
            {
              onSuccess: () => toast(active ? t.trips.resumedToast : t.trips.pausedToast, { id: `active-${trip.id}` }),
              onError: (error) => {
                if (!(error instanceof SessionExpiredError)) toast.error(t.trips.activeFailed, { id: `active-${trip.id}` });
              },
            },
          );
        }}
      />
      {t.trips.active}
    </label>
  );
}

/** "Изтрий" in the card's footer, behind the same confirmation as in the editor. */
function DeleteTrip({ trip, className }: { trip: Trip; className?: string }) {
  const { t } = useI18n();
  const remove = useDeleteTrip();
  const [confirming, setConfirming] = useState(false);
  return (
    <div className={className}>
      <QuietButton danger onClick={() => setConfirming(true)}>
        {t.trips.delete}
      </QuietButton>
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
            },
            onError: (error) => {
              setConfirming(false);
              if (!(error instanceof SessionExpiredError)) toast.error(errorMessage(error, t));
            },
          })
        }
      />
    </div>
  );
}

/**
 * An upcoming trip, laid out like the carrier demo: the date block and route on the left, the
 * transporter with its free spots on the right, and a footer with the cars waiting along the route,
 * the "Активен" switch, the trip's loads and delete. The stepper is the thing a carrier touches
 * most, so it changes the trip right here; the title opens the editor for everything else.
 */
export function TripCard({
  trip,
  today,
  highlight,
  carsWaiting = 0,
}: {
  trip: Trip;
  today: string;
  highlight?: number;
  /** Cars on dealers' loads that fit this trip (lib/loads.ts carsWaitingByTrip). */
  carsWaiting?: number;
}) {
  const { t, locale } = useI18n();
  const queryClient = useQueryClient();
  const ref = useRef<HTMLElement>(null);
  const spotsLabelId = useId();
  const titleId = useId();
  const stops = sortedStops(trip);
  const relative = relativeDay(trip.departureDate, today, t.trips);

  // `highlight` is a token that changes on every save: restart the one-off glow each time.
  useEffect(() => {
    const card = ref.current;
    if (highlight === undefined || !card) return;
    card.scrollIntoView({ block: "nearest" });
    card.classList.remove("card-highlight");
    void card.offsetWidth;
    card.classList.add("card-highlight");
  }, [highlight]);

  const changeSpots = (next: number) =>
    setFreeSpots(queryClient, trip, next, () => toast.error(t.trips.spotsSaveFailed, { id: `spots-${trip.id}` }));

  return (
    <article ref={ref} aria-labelledby={titleId} className="card overflow-hidden">
      <div className="grid gap-5 p-4 sm:p-5 md:grid-cols-[minmax(0,1fr)_22rem] md:gap-8">
        <div className={cn("min-w-0 transition-opacity duration-normal ease-out", !trip.active && "opacity-60")}>
          <div className="flex items-start gap-3.5">
            <DateBlock iso={trip.departureDate} />
            <div className="min-w-0 pt-0.5">
              <h3 id={titleId} className="text-[1.375rem] leading-tight">
                <Link
                  to={`/trips/${trip.id}`}
                  aria-label={`${t.trips.edit}: ${formatDayShort(trip.departureDate, locale)}, ${routeText(stops)}`}
                  className="rounded-[0.25rem] decoration-primary/40 underline-offset-4 hover:underline"
                >
                  {tripTitle(trip)}
                </Link>
              </h3>
              <p className="mt-1 text-sm text-muted-foreground">
                {t.trips.departs(formatDayShort(trip.departureDate, locale))}
                {relative && (
                  <>
                    {", "}
                    <span className="font-semibold text-foreground">{relative}</span>
                  </>
                )}
                {!trip.active && <span className="tag tag-plain ml-2 align-middle">{t.trips.paused}</span>}
              </p>
            </div>
          </div>
          <RouteLine stops={stops} className="mt-5 md:pr-2" />
          <TripPrice trip={trip} className="mt-5" />
        </div>

        <div className="rounded-control bg-muted px-4 pb-4 pt-4">
          <Truck free={trip.freeSpots} capacity={trip.capacity} className="mx-auto max-w-[20rem]" />
          <div className="mt-3 flex items-center justify-between gap-3">
            <div className="min-w-0">
              <p id={spotsLabelId} className="whitespace-nowrap font-display text-[1.125rem] font-semibold leading-tight">
                {t.trips.freeSpots}
              </p>
              <p className="mt-0.5 text-sm text-muted-foreground">
                {trip.freeSpots === 0 ? <span className="tag tag-plain">{t.trips.full}</span> : t.trips.capacityOf(trip.capacity)}
              </p>
            </div>
            <FreeSpotsStepper
              value={trip.freeSpots}
              onChange={changeSpots}
              label={t.trips.freeSpots}
              describedBy={spotsLabelId}
              max={trip.capacity}
              size="lg"
            />
          </div>
        </div>
      </div>

      {/* Phones: the cars waiting with delete beside them, then the switch and the loads. Wider: one row. */}
      <div className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-4 gap-y-2 border-t border-border px-4 py-2.5 sm:flex sm:flex-wrap sm:justify-between sm:gap-x-6 sm:px-5">
        <p className="col-start-1 row-start-1 flex flex-wrap items-baseline gap-x-5 gap-y-1 text-sm text-muted-foreground">
          {trip.active ? (
            <span>
              <span className={cn("figure mr-1.5 text-[1.0625rem]", carsWaiting > 0 ? "text-primary" : "text-foreground")}>
                {carsWaiting}
              </span>
              {t.trips.carsWaiting(carsWaiting)}
            </span>
          ) : (
            <span className="font-medium text-foreground">{t.trips.pausedText}</span>
          )}
          {trip.contactRevealCount > 0 && <span>{t.trips.reveals(trip.contactRevealCount)}</span>}
        </p>
        <div className="contents sm:flex sm:flex-wrap sm:items-center sm:gap-x-4 sm:gap-y-2">
          <ActiveSwitch trip={trip} describedBy={titleId} className="col-start-1 row-start-2" />
          <Link to={`/loads?trip=${trip.id}`} className="btn-small col-start-2 row-start-2 justify-self-end">
            {t.trips.loadsLink} →
          </Link>
          <DeleteTrip trip={trip} className="col-start-2 row-start-1 justify-self-end" />
        </div>
      </div>
    </article>
  );
}

/** A finished trip: quieter, no stepper; copying it is the useful thing now. */
export function PastTripCard({ trip }: { trip: Trip }) {
  const { t, locale } = useI18n();
  const stops = sortedStops(trip);
  return (
    <article className="card flex flex-wrap items-center gap-x-4 gap-y-3 p-4 sm:px-5">
      <DateBlock iso={trip.departureDate} muted />
      <div className="min-w-0 flex-1">
        <h3 className="truncate text-[1.1875rem] leading-tight">
          <Link
            to={`/trips/${trip.id}`}
            aria-label={`${t.trips.open}: ${formatDayShort(trip.departureDate, locale)}, ${routeText(stops)}`}
            className="rounded-[0.25rem] decoration-primary/40 underline-offset-4 hover:underline"
          >
            {tripTitle(trip)}
          </Link>
        </h3>
        <p className="mt-0.5 truncate text-sm text-muted-foreground">
          {t.trips.departed(formatDayShort(trip.departureDate, locale))}
          {" · "}
          {trip.pricePerCar === null
            ? t.trips.priceNegotiable
            : t.trips.pricePerCar(formatPrice(trip.pricePerCar, locale))}
        </p>
      </div>
      <div className="flex items-center gap-2">
        <Link to={`/trips/new?from=${trip.id}&reverse=1`} className="btn-small">
          {t.editor.returnTrip}
        </Link>
        <Link to={`/trips/new?from=${trip.id}`} className="btn-small">
          {t.editor.copy}
        </Link>
      </div>
    </article>
  );
}
