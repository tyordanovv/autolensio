import { useEffect, useRef } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { formatEurCents } from '@/lib/format';
import { formatDayRange, formatDayShort, toIsoDate } from '@/lib/transportDates';
import { loadStatus, loadTitle, type TransportLoad } from '@/lib/transportLoads';
import { cn } from '@/lib/utils';
import { CarLot } from './CarLot';
import { DateBlock } from './DateBlock';
import { RouteLine } from './RouteLine';
import { usePickupTimingText } from './timing';

/** Links that open the editor panel over the list; `fromList` lets closing it go back a step. */
const panel = (search: string) => ({ to: { search }, state: { fromList: true } });

export function LoadPrice({ load, className }: { load: TransportLoad; className?: string }) {
  const { t, i18n } = useTranslation();
  if (load.pricePerCar === null) {
    return <p className={cn('font-display text-[1.0625rem] font-semibold', className)}>{t('transport.noPrice')}</p>;
  }
  return (
    <p className={cn('flex items-baseline gap-1.5', className)}>
      <span className="figure text-[1.1875rem]">{formatEurCents(load.pricePerCar, i18n.language)}</span>
      <span className="text-sm text-muted-foreground">{t('transport.perCar')}</span>
    </p>
  );
}

/** The cars of a load: drawn, counted, and listed line by line, the ones that don't run marked. */
function CarsPanel({ load }: { load: TransportLoad }) {
  const { t } = useTranslation();
  return (
    <div className="rounded-[var(--radius-control)] bg-muted px-4 pb-4 pt-4">
      <CarLot
        lines={load.cars.map((car, i) => ({ key: String(i), count: car.count }))}
        size={load.carCount <= 4 ? 'lg' : load.carCount <= 10 ? 'md' : 'sm'}
      />
      <div className="mt-3 flex items-baseline justify-between gap-3">
        <p className="font-display text-[1.125rem] font-semibold leading-tight">{t('transport.carsToMove')}</p>
        <p className="figure text-[1.75rem]">{load.carCount}</p>
      </div>
      <ul className="mt-2 space-y-1 text-[0.9375rem]">
        {load.cars.map((car, i) => (
          <li key={i} className="flex items-baseline justify-between gap-3">
            <span className="min-w-0 truncate">
              {car.description}
              {car.year !== null && <span className="text-muted-foreground"> · {car.year}</span>}
            </span>
            <span className="flex shrink-0 items-baseline gap-2">
              {car.drivable === false && <span className="tag tag-ink">{t('transport.notDrivable', { count: car.count })}</span>}
              <span className="font-display font-semibold tabular-nums text-muted-foreground">× {car.count}</span>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}

/**
 * An open load, laid out like the carrier app's trip card: the first pickup day, the way and the
 * price on the left, the cars on the right, and a footer with how many carriers' trips go its way
 * on its days (a link to them), how many carriers asked for the contact, and what to do next. The
 * title opens the editor. A load whose pickup days have passed is dimmed: carriers no longer see
 * it until it gets new days.
 */
export function LoadCard({
  load,
  today,
  highlight,
  onFound,
  onDelete,
}: {
  load: TransportLoad;
  today: string;
  /** Changes on every save of this load: the card glows once each time. */
  highlight?: number;
  onFound: () => void;
  onDelete: () => void;
}) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const ref = useRef<HTMLElement>(null);
  const timing = usePickupTimingText();
  const expired = loadStatus(load, today) === 'expired';
  const relative = expired ? '' : timing(load.pickupFrom, load.pickupTo, today);
  const reveals = load.contactRevealCount ?? 0;
  const trips = load.matchingTripIds.length;

  useEffect(() => {
    const card = ref.current;
    if (highlight === undefined || !card) return;
    card.scrollIntoView({ block: 'nearest' });
    card.classList.remove('card-highlight');
    void card.offsetWidth;
    card.classList.add('card-highlight');
  }, [highlight]);

  return (
    <article ref={ref} aria-label={loadTitle(load)} className="card overflow-hidden">
      <div className="grid gap-5 p-4 sm:p-5 md:grid-cols-[minmax(0,1fr)_20rem] md:gap-8">
        <div className={cn('min-w-0 transition-opacity duration-normal ease-out', expired && 'opacity-60')}>
          <div className="flex items-start gap-3.5">
            <DateBlock iso={load.pickupFrom} />
            <div className="min-w-0 pt-0.5">
              <h3 className="text-[1.375rem] leading-tight">
                <Link
                  {...panel(`?edit=${load.id}`)}
                  aria-label={`${t('transport.edit')}: ${loadTitle(load)}, ${formatDayRange(load.pickupFrom, load.pickupTo, lang)}`}
                  className="rounded-[0.25rem] decoration-primary/40 underline-offset-4 hover:underline focus-ring"
                >
                  {loadTitle(load)}
                </Link>
              </h3>
              <p className="mt-1 text-sm text-muted-foreground">
                {t('transport.pickup', { range: formatDayRange(load.pickupFrom, load.pickupTo, lang) })}
                {relative && (
                  <>
                    {', '}
                    <span className="font-semibold text-foreground">{relative}</span>
                  </>
                )}
                {expired && <span className="tag tag-plain ml-2 align-middle">{t('transport.statusExpired')}</span>}
              </p>
            </div>
          </div>
          <RouteLine
            from={{ country: load.fromCountry, city: load.fromCity }}
            to={{ country: load.toCountry, city: load.toCity }}
            className="mt-5 md:pr-2"
          />
          <LoadPrice load={load} className="mt-5" />
        </div>

        <CarsPanel load={load} />
      </div>

      <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2 border-t border-border px-4 py-2.5 sm:px-5">
        <p className="flex flex-wrap items-baseline gap-x-2 gap-y-1 text-sm text-muted-foreground">
          {expired ? (
            <span className="font-medium text-foreground">{t('transport.expiredText')}</span>
          ) : (
            <>
              {trips > 0 ? (
                <Link
                  to={`/transport/trips?load=${load.id}`}
                  aria-label={t('transport.tripsFitLabel', { count: trips, title: loadTitle(load) })}
                  className="rounded-[0.25rem] font-semibold text-primary underline decoration-primary/40 underline-offset-4 hover:decoration-current focus-ring"
                >
                  <span className="figure mr-1.5 text-[1.0625rem]">{trips}</span>
                  {t('transport.tripsFitText', { count: trips })}
                </Link>
              ) : (
                <span>{t('transport.noTripsFit')}</span>
              )}
              <span aria-hidden="true">·</span>
              {reveals > 0 ? (
                <span>
                  <span className="figure mr-1.5 text-[1.0625rem] text-primary">{reveals}</span>
                  {t('transport.revealsText', { count: reveals })}
                </span>
              ) : (
                <span>{t('transport.noReveals')}</span>
              )}
            </>
          )}
        </p>
        <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
          {expired && (
            <Link {...panel(`?edit=${load.id}`)} className="btn-small">
              {t('transport.newDates')}
            </Link>
          )}
          <button type="button" className="btn-small" onClick={onFound}>
            {t('transport.found')}
          </button>
          <Link {...panel(`?copy=${load.id}`)} className="btn-quiet">
            {t('transport.copy')}
          </Link>
          <button type="button" className="btn-quiet is-danger" onClick={onDelete}>
            {t('transport.delete')}
          </button>
        </div>
      </div>
    </article>
  );
}

/** A load the dealer closed: quieter, no editing; copying it is the useful thing now. */
export function ClosedLoadRow({ load, onDelete }: { load: TransportLoad; onDelete: () => void }) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const reveals = load.contactRevealCount ?? 0;
  const facts = [
    load.closedAt
      ? t('transport.closedOn', { day: formatDayShort(toIsoDate(new Date(load.closedAt)), lang) })
      : t('transport.pickup', { range: formatDayRange(load.pickupFrom, load.pickupTo, lang) }),
    t('transport.cars', { count: load.carCount }),
    reveals > 0 ? t('transport.reveals', { count: reveals }) : null,
  ].filter(Boolean);

  return (
    <article className="card flex flex-wrap items-center gap-x-4 gap-y-3 p-4 sm:px-5">
      <DateBlock iso={load.pickupFrom} muted />
      <div className="min-w-0 flex-1">
        <h3 className="truncate text-[1.1875rem] leading-tight">{loadTitle(load)}</h3>
        <p className="mt-0.5 truncate text-sm text-muted-foreground">{facts.join(' · ')}</p>
      </div>
      <div className="flex items-center gap-x-4">
        <Link {...panel(`?copy=${load.id}`)} className="btn-small">
          {t('transport.copyAsNew')}
        </Link>
        <button type="button" className="btn-quiet is-danger" onClick={onDelete}>
          {t('transport.delete')}
        </button>
      </div>
    </article>
  );
}
