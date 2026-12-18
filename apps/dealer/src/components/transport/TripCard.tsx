import { useEffect, useRef } from 'react';
import { useTranslation } from 'react-i18next';
import { toast } from 'sonner';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { useRevealTripContact, useTripContact } from '@/hooks/useDashboard';
import { formatEurCents } from '@/lib/format';
import { formatDayShort } from '@/lib/transportDates';
import { loadTitle, type TransportLoad } from '@/lib/transportLoads';
import { sortedStops, telHref, tripTitle, type CarrierTrip } from '@/lib/transportTrips';
import { cn } from '@/lib/utils';
import { isNotFoundError } from '@/services/dashboardApi';
import { DateBlock } from './DateBlock';
import { StopsLine } from './RouteLine';
import { Transporter } from './Transporter';
import { usePickupTimingText } from './timing';

function TripPrice({ price, className }: { price: number | null; className?: string }) {
  const { t, i18n } = useTranslation();
  if (price === null) {
    return <p className={cn('font-display text-[1.0625rem] font-semibold', className)}>{t('transport.trips.negotiable')}</p>;
  }
  return (
    <p className={cn('flex items-baseline gap-1.5', className)}>
      <span className="figure text-[1.1875rem]">{formatEurCents(price, i18n.language)}</span>
      <span className="text-sm text-muted-foreground">{t('transport.perCar')}</span>
    </p>
  );
}

/** The transporter as the carrier keeps it: its bays drawn, the free ones counted. */
function SpotsPanel({ trip }: { trip: CarrierTrip }) {
  const { t } = useTranslation();
  return (
    <div className="rounded-[var(--radius-control)] bg-muted px-4 pb-4 pt-3">
      <Transporter free={trip.freeSpots} capacity={trip.capacity} />
      <div className="mt-2 flex items-baseline justify-between gap-3">
        <p className="font-display text-[1.125rem] font-semibold leading-tight">{t('transport.trips.freeSpots')}</p>
        <p className="figure text-[1.75rem] text-primary">{trip.freeSpots}</p>
      </div>
      <p className="mt-0.5 text-right text-sm text-muted-foreground">{t('transport.trips.ofCapacity', { count: trip.capacity })}</p>
    </div>
  );
}

/**
 * Who drives, whether the Autolensio team checked the company, and "Покажи контакта". The contact
 * is one POST, which the carrier sees as "N автокъщи поискаха контакта ти"; it then stays on the
 * card for the session and focus moves to the phone. A 404 means the trip left the board
 * meanwhile (paused, full, departed): the list refreshes without it.
 */
function CarrierFooter({ trip }: { trip: CarrierTrip }) {
  const { t } = useTranslation();
  const contact = useTripContact(trip.id).data;
  const reveal = useRevealTripContact();
  const firstLink = useRef<HTMLAnchorElement>(null);
  const asked = useRef(false);

  useEffect(() => {
    if (!contact || !asked.current) return;
    asked.current = false;
    firstLink.current?.focus();
  }, [contact]);

  const onReveal = () => {
    asked.current = true;
    reveal.mutate(trip.id, {
      onError: (error) => {
        asked.current = false;
        if (isSessionExpiredError(error)) return;
        toast.error(t(isNotFoundError(error) ? 'transport.trips.gone' : 'transport.trips.revealFailed'), {
          id: `trip-contact-${trip.id}`,
        });
      },
    });
  };

  const company = contact?.companyName ?? trip.carrierCompanyName ?? t('transport.trips.carrierUnknown');
  const tel = telHref(contact?.phone);

  return (
    <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-3 border-t border-border px-4 py-3 sm:px-5">
      <p className="flex min-w-0 flex-wrap items-center gap-x-2.5 gap-y-1">
        <span className="font-display text-[1.0625rem] font-semibold leading-tight">{company}</span>
        {trip.carrierCity && <span className="text-sm text-muted-foreground">{trip.carrierCity}</span>}
        <span
          className={cn('tag', trip.carrierVerified ? 'tag-blue' : 'tag-plain')}
          title={t(trip.carrierVerified ? 'transport.trips.verifiedHint' : 'transport.trips.unverifiedHint')}
        >
          {t(trip.carrierVerified ? 'transport.trips.verified' : 'transport.trips.unverified')}
        </span>
      </p>
      {contact ? (
        <p className="flex flex-wrap items-baseline gap-x-5 gap-y-1">
          {tel && contact.phone && (
            <a
              ref={firstLink}
              href={tel}
              aria-label={`${t('transport.trips.call')}: ${contact.phone}`}
              className="figure rounded-[0.25rem] text-[1.375rem] text-primary underline-offset-4 hover:underline focus-ring"
            >
              {contact.phone}
            </a>
          )}
          <a
            ref={tel ? undefined : firstLink}
            href={`mailto:${contact.email}`}
            aria-label={`${t('transport.trips.write')}: ${contact.email}`}
            className="rounded-[0.25rem] text-[0.9375rem] text-primary underline-offset-4 hover:underline focus-ring"
          >
            {contact.email}
          </a>
        </p>
      ) : (
        <button type="button" className="btn-small is-primary" onClick={onReveal} disabled={reveal.isPending}>
          {reveal.isPending && <span className="spinner h-4 w-4" aria-hidden="true" />}
          {t('transport.trips.showContact')}
        </button>
      )}
    </div>
  );
}

/**
 * A carrier's trip, laid out like the dealer's own load card: the departure day, the way with its
 * stops and the price on the left, the transporter with its free bays on the right, the carrier
 * and the contact in the footer. `fits` names the dealer's open loads this trip fits.
 */
export function TripCard({ trip, today, fits }: { trip: CarrierTrip; today: string; fits?: readonly TransportLoad[] }) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const timing = usePickupTimingText();
  const relative = timing(trip.departureDate, trip.departureDate, today);
  const stops = sortedStops(trip).map((stop) => ({ country: stop.countryCode, city: stop.city }));
  const title = tripTitle(trip);

  return (
    <article aria-label={`${title}, ${formatDayShort(trip.departureDate, lang)}`} className="card overflow-hidden">
      <div className="grid gap-5 p-4 sm:p-5 md:grid-cols-[minmax(0,1fr)_20rem] md:gap-8">
        <div className="min-w-0">
          <div className="flex items-start gap-3.5">
            <DateBlock iso={trip.departureDate} />
            <div className="min-w-0 pt-0.5">
              <h3 className="text-[1.375rem] leading-tight">{title}</h3>
              <p className="mt-1 text-sm text-muted-foreground">
                {t('transport.trips.departs', { day: formatDayShort(trip.departureDate, lang) })}
                {relative && (
                  <>
                    {', '}
                    <span className="font-semibold text-foreground">{relative}</span>
                  </>
                )}
              </p>
              {fits && fits.length > 0 && (
                <ul className="mt-2 flex flex-wrap gap-1.5">
                  {fits.map((load) => (
                    <li key={load.id} className="tag tag-blue max-w-full">
                      <span className="min-w-0 truncate">{t('transport.trips.fitsLoad', { title: loadTitle(load) })}</span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
          <StopsLine stops={stops} className="mt-5 md:pr-2" />
          <TripPrice price={trip.pricePerCar} className="mt-5" />
        </div>

        <SpotsPanel trip={trip} />
      </div>

      <CarrierFooter trip={trip} />
    </article>
  );
}
