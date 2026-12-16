import { useId, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { toast } from "sonner";
import { ApiError, errorMessage, SessionExpiredError } from "@/lib/api";
import { countryName } from "@/lib/countries";
import { formatDayRange, formatDayShort } from "@/lib/dates";
import { useI18n } from "@/lib/i18n";
import { loadTitle, useLoadContact, useRevealLoadContact, type Load } from "@/lib/loads";
import { formatPrice } from "@/lib/price";
import { tripTitle } from "@/lib/route";
import type { Trip } from "@/lib/trips";
import { useLoadAge } from "@/lib/useLoadAge";
import { DateBlock } from "./TripCard";
import { LoadsMap } from "./LoadsMap";
import { Sheet, SheetBody, SheetFooter } from "./Sheet";
import { BayStrip } from "./Truck";
import { Button, ButtonLink, QuietLink } from "./ui";

/**
 * "Покажи контакта": one POST, which the dealer sees as "N превозвачи поискаха контакта". A 404
 * means the dealer closed the load meanwhile; the list drops it on the refetch that follows.
 */
function useReveal(load: Load) {
  const { t } = useI18n();
  const reveal = useRevealLoadContact();
  const run = () =>
    reveal.mutate(load.id, {
      onError: (error) => {
        if (error instanceof SessionExpiredError) return;
        toast.error(error instanceof ApiError && error.status === 404 ? t.loads.closedMeanwhile : errorMessage(error, t), {
          id: `load-contact-${load.id}`,
        });
      },
    });
  return { run, pending: reveal.isPending };
}

function Fact({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="min-w-0 px-3.5 py-3">
      <dt className="text-[0.8125rem] text-muted-foreground">{label}</dt>
      <dd className="mt-1 truncate font-display text-[1.0625rem] font-semibold leading-tight">{children}</dd>
    </div>
  );
}

/**
 * One load, opened from Заявки (/loads?load=:id) in the same side panel as the trip editor: where
 * it goes on the map, the facts, which of the carrier's trips it fits (or a way to post one for
 * it), and the dealer's contact. The deal itself is agreed by phone; nothing is booked here.
 */
export function LoadSheet({
  load,
  tripsById,
  onClose,
}: {
  /** Undefined when the address names a load that is no longer listed. */
  load: Load | undefined;
  tripsById: Map<number, Trip>;
  onClose: () => void;
}) {
  const { t } = useI18n();

  if (!load) {
    return (
      <Sheet eyebrow={t.loads.title} title={t.loads.title} onClose={onClose}>
        <SheetBody>
          <p className="text-[1.0625rem]" role="alert">
            {t.loads.notFound}
          </p>
          <QuietLink to="/loads" className="mt-4">
            {t.loads.showAll}
          </QuietLink>
        </SheetBody>
      </Sheet>
    );
  }

  return <LoadDetails load={load} tripsById={tripsById} onClose={onClose} />;
}

function LoadDetails({ load, tripsById, onClose }: { load: Load; tripsById: Map<number, Trip>; onClose: () => void }) {
  const { t, lang, locale } = useI18n();
  const contactId = useId();
  const age = useLoadAge();
  const contact = useLoadContact(load.id).data;
  const reveal = useReveal(load);
  const trips = load.matchingTripIds.map((id) => tripsById.get(id)).filter((trip): trip is Trip => trip !== undefined);
  const title = loadTitle(load);
  const tel = contact?.phone ? `tel:${contact.phone.replace(/[^\d+]/g, "")}` : null;

  return (
    <Sheet eyebrow={t.loads.requestNo(load.id)} title={title} onClose={onClose}>
      <SheetBody>
        <p className="flex flex-wrap items-center gap-x-2 gap-y-1 text-sm">
          <span className="tag tag-plain">{t.loads.dealerTag}</span>
          {load.dealerName && <span className="font-semibold">{load.dealerName}</span>}
          {load.dealerCity && <span className="text-muted-foreground">· {load.dealerCity}</span>}
        </p>

        <div className="mt-4 overflow-hidden rounded-card bg-band text-band-foreground">
          <LoadsMap trips={trips} loads={[load]} activeId={load.id} tooltip={false} aspect={1.9} />
          <div className="flex items-start justify-between gap-4 border-t border-band-foreground/10 px-4 py-3">
            <div className="min-w-0">
              <p className="text-[0.8125rem] text-band-muted">{t.loads.pickup}</p>
              <p className="mt-0.5 truncate font-display text-[1.125rem] font-semibold leading-tight">
                {load.fromCity}{" "}
                <abbr title={countryName(load.fromCountry, lang)} className="text-[0.8125rem] text-band-muted no-underline">
                  {load.fromCountry}
                </abbr>
              </p>
              <p className="mt-0.5 text-[0.8125rem] text-band-muted">{formatDayRange(load.pickupFrom, load.pickupTo, locale)}</p>
            </div>
            <div className="min-w-0 text-right">
              <p className="text-[0.8125rem] text-band-muted">{t.loads.delivery}</p>
              <p className="mt-0.5 truncate font-display text-[1.125rem] font-semibold leading-tight">
                {load.toCity}{" "}
                <abbr title={countryName(load.toCountry, lang)} className="text-[0.8125rem] text-band-muted no-underline">
                  {load.toCountry}
                </abbr>
              </p>
            </div>
          </div>
        </div>

        {/* Every line, with whether it runs; a single line from before dealers were asked adds nothing to the title. */}
        {(load.cars.length > 1 || load.cars.some((car) => car.drivable !== null)) && (
          <ul aria-label={t.loads.carLines} className="mt-4 divide-y divide-border rounded-control border border-border">
            {load.cars.map((car, i) => (
              <li key={i} className="flex items-baseline justify-between gap-3 px-3.5 py-2.5">
                <span className="min-w-0 truncate font-semibold">
                  {car.description}
                  {car.year !== null && <span className="font-normal text-muted-foreground"> · {car.year}</span>}
                </span>
                <span className="flex shrink-0 items-baseline gap-2.5">
                  {car.drivable === false && <span className="tag tag-ink">{t.loads.notDrivable(car.count, car.count)}</span>}
                  {car.drivable === true && <span className="text-sm text-muted-foreground">{t.loads.drivable}</span>}
                  <span className="font-display font-semibold tabular-nums text-muted-foreground">× {car.count}</span>
                </span>
              </li>
            ))}
          </ul>
        )}

        <dl className="mt-4 grid grid-cols-3 divide-x divide-border rounded-control border border-border">
          <Fact label={t.loads.countLabel}>{t.loads.cars(load.carCount)}</Fact>
          <Fact label={t.loads.priceLabel}>
            {load.pricePerCar === null ? (
              t.loads.noPrice
            ) : (
              <>
                {formatPrice(load.pricePerCar, locale)}
                {load.carCount > 1 && <span className="ml-1 text-sm font-normal text-muted-foreground">{t.trips.perCar}</span>}
              </>
            )}
          </Fact>
          <Fact label={t.loads.postedLabel}>{age(load)}</Fact>
        </dl>
        {load.pricePerCar === null && <p className="field-hint">{t.loads.noPriceHint}</p>}

        <section aria-labelledby={`${contactId}-trips`} className="mt-6">
          <h3 id={`${contactId}-trips`} className="text-[1.25rem]">
            {t.loads.yourTrips}
          </h3>
          {trips.length > 0 ? (
            <ul className="mt-3 space-y-2">
              {trips.map((trip) => (
                <li key={trip.id}>
                  <Link
                    to={`/trips/${trip.id}`}
                    className="flex items-center gap-3 rounded-control border border-border px-3 py-2.5 transition-colors duration-fast ease-out hover:border-input"
                  >
                    <DateBlock iso={trip.departureDate} />
                    <span className="min-w-0 flex-1">
                      <span className="block truncate font-display text-[1.0625rem] font-semibold leading-tight">{tripTitle(trip)}</span>
                      <span className="mt-0.5 block text-sm text-muted-foreground">
                        {formatDayShort(trip.departureDate, locale)} · {t.trips.freeSpotsCount(trip.freeSpots)}
                      </span>
                    </span>
                    <span className="rounded-[0.25rem] bg-band px-1.5 py-1">
                      <BayStrip free={trip.freeSpots} capacity={trip.capacity} />
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
          ) : (
            <>
              <p className="mt-1.5 text-[0.9375rem] text-muted-foreground">{t.loads.noTripFits}</p>
              <ButtonLink to={`/trips/new?load=${load.id}`} variant="secondary" className="mt-4">
                <span aria-hidden="true">+</span> {t.loads.planTrip}
              </ButtonLink>
            </>
          )}
        </section>

        <section aria-labelledby={`${contactId}-contact`} className="mt-6 border-t border-border pt-5">
          <h3 id={`${contactId}-contact`} className="text-[1.25rem]">
            {t.loads.contactTitle}
          </h3>
          <div id={contactId} aria-live="polite">
            {contact ? (
              <div className="mt-3 space-y-1.5">
                <p className="sr-only">{t.loads.contactFor(contact.dealerName ?? load.dealerName ?? t.loads.dealerTag)}</p>
                {contact.contactName && <p className="text-[0.9375rem]">{contact.contactName}</p>}
                {contact.phone && tel && (
                  <p>
                    <a
                      href={tel}
                      aria-label={`${t.loads.call}: ${contact.phone}`}
                      className="figure rounded-[0.25rem] text-[1.5rem] text-primary underline-offset-4 hover:underline"
                    >
                      {contact.phone}
                    </a>
                  </p>
                )}
                <p>
                  <a href={`mailto:${contact.email}`} className="rounded-[0.25rem] text-[0.9375rem] text-primary underline-offset-4 hover:underline">
                    {contact.email}
                  </a>
                </p>
              </div>
            ) : (
              <p className="mt-1.5 text-[0.9375rem] text-muted-foreground">{t.loads.contactHint}</p>
            )}
          </div>
        </section>
      </SheetBody>

      <SheetFooter>
        <p className="min-w-0 flex-1 truncate text-sm text-muted-foreground">
          {load.fromCity} → {load.toCity} · {t.loads.pickupShort(formatDayRange(load.pickupFrom, load.pickupTo, locale))}
        </p>
        {contact ? (
          tel ? (
            <a href={tel} className="btn btn-primary w-full sm:w-auto">
              {t.loads.call}
            </a>
          ) : null
        ) : (
          <Button className="w-full sm:w-auto" onClick={reveal.run} loading={reveal.pending} aria-controls={contactId}>
            {t.loads.showContact}
          </Button>
        )}
      </SheetFooter>
    </Sheet>
  );
}
