import type { ReactNode } from "react";
import { Link, NavLink } from "react-router-dom";
import { cn } from "@/lib/cn";
import { formatDayShort, isPast, relativeDay, todayIso } from "@/lib/dates";
import { useI18n } from "@/lib/i18n";
import { isOnMyRoutes, useLoads } from "@/lib/loads";
import { useMe } from "@/lib/profile";
import { useTrips } from "@/lib/trips";
import { Logo, LogoMark, Wordmark } from "./brand";
import { tripTitle } from "@/lib/route";
import { BayStrip } from "./Truck";

const sideNavClass = ({ isActive }: { isActive: boolean }) =>
  cn(
    "relative flex h-10 items-center justify-between gap-3 rounded-[0.375rem] px-3 text-[0.9375rem] font-medium transition-colors duration-fast ease-out",
    "before:absolute before:inset-y-2 before:left-0 before:w-[2px] before:rounded-full before:bg-band-signal before:transition-opacity before:duration-fast",
    isActive
      ? "bg-band-foreground/[0.08] text-band-foreground before:opacity-100"
      : "text-band-muted before:opacity-0 hover:bg-band-foreground/[0.05] hover:text-band-foreground",
  );

const topNavClass = ({ isActive }: { isActive: boolean }) =>
  cn(
    // Three links beside the logo: a little less padding on the narrowest phones (360px) keeps them on one line.
    "relative inline-flex h-14 items-center px-2 font-display text-[1.0625rem] font-semibold transition-colors duration-fast ease-out min-[400px]:px-2.5",
    "after:absolute after:inset-x-2 after:bottom-0 min-[400px]:after:inset-x-2.5 after:h-[2px] after:origin-left after:bg-band-signal after:transition-transform after:duration-normal after:ease-out",
    isActive ? "text-band-foreground after:scale-x-100" : "text-band-muted after:scale-x-0 hover:text-band-foreground",
  );

/** "Транс Авто ООД" → "ТА": the company card's monogram, legal forms left out. */
function initials(name: string | null): string {
  const words = (name ?? "")
    .split(/\s+/)
    .filter((word) => word && !/^(е?оод|ад|еад|ет|ltd|llc|gmbh|srl|doo)\.?$/i.test(word.replace(/["„“”]/g, "")));
  const letters = words.slice(0, 2).map((word) => word.replace(/^["„“”]+/, "").charAt(0));
  return letters.join("").toLocaleUpperCase() || "·";
}

/*
 * The trip count, the load count and the next trip read /carrier/trips and /carrier/loads, so they
 * are mounted only once the account is known to be a carrier: a dealer's session must never ask
 * for /carrier/** (a 403 there would end the session before the "wrong app" screen could explain).
 */
function useUpcomingTrips() {
  const trips = useTrips();
  const today = todayIso();
  return trips.data ? trips.data.filter((trip) => !isPast(trip.departureDate, today)) : undefined;
}

function TripCount() {
  const upcoming = useUpcomingTrips();
  if (!upcoming) return null;
  return <span className="figure text-[0.875rem] text-band-signal">{upcoming.length}</span>;
}

/** Loads on the carrier's own trips: the ones worth opening Заявки for. */
function LoadCount() {
  const count = useLoads().data?.filter(isOnMyRoutes).length ?? 0;
  if (count === 0) return null;
  return <span className="figure text-[0.875rem] text-band-signal">{count}</span>;
}

function NextTrip() {
  const { t, locale } = useI18n();
  const next = useUpcomingTrips()?.[0];
  if (!next) return null;
  return (
    <>
      <div aria-hidden="true" className="mx-5 my-5 h-px bg-band-foreground/10" />
      <Link
        to={`/trips/${next.id}`}
        className="mx-3 block rounded-[0.375rem] px-2 py-2 transition-colors duration-fast ease-out hover:bg-band-foreground/[0.05]"
      >
        <span className="block text-[0.75rem] text-band-muted">{t.shell.nextTrip}</span>
        <span className="mt-1 block font-display text-[1.0625rem] font-semibold leading-tight text-band-foreground">
          {tripTitle(next)}
        </span>
        <span className="mt-0.5 block text-[0.75rem] text-band-muted">
          {[formatDayShort(next.departureDate, locale), relativeDay(next.departureDate, todayIso(), t.trips)]
            .filter(Boolean)
            .join(" · ")}
        </span>
        <BayStrip free={next.freeSpots} capacity={next.capacity} className="mt-2.5" />
        <span className="sr-only">{t.trips.freeSpotsCount(next.freeSpots)}</span>
      </Link>
    </>
  );
}

function CompanyCard() {
  const { t } = useI18n();
  const me = useMe();
  if (!me.data) return null;
  const verified = me.data.carrierVerified;
  return (
    <Link
      to="/profile"
      className="flex items-center gap-2.5 rounded-control border border-band-foreground/10 bg-band-foreground/[0.04] p-3 transition-colors duration-fast ease-out hover:bg-band-foreground/[0.07]"
    >
      <span
        aria-hidden="true"
        className="grid h-9 w-9 shrink-0 place-items-center rounded-[0.375rem] bg-primary font-display text-[0.875rem] font-bold text-primary-foreground"
      >
        {initials(me.data.companyName)}
      </span>
      <span className="min-w-0">
        <span className="block truncate text-[0.875rem] font-semibold leading-tight text-band-foreground">
          {me.data.companyName}
        </span>
        <span className={cn("mt-0.5 block text-[0.75rem] leading-tight", verified ? "text-band-signal" : "text-band-muted")}>
          {verified ? `✓ ${t.shell.companyVerified}` : t.shell.companyPending}
        </span>
      </span>
    </Link>
  );
}

/**
 * The signed-in frame, as in the carrier demo: on wide screens an ink sidebar with the brand, the
 * destinations (Заявки with the number of loads on the carrier's routes), the next trip and the
 * company; on phones and tablets an ink bar on top.
 */
export function AppShell({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const me = useMe();
  const isCarrier = me.data?.accountType === "CARRIER";

  return (
    <div className="min-h-dvh lg:pl-56">
      <aside className="fixed inset-y-0 left-0 z-20 hidden w-56 flex-col overflow-y-auto bg-band text-band-foreground lg:flex">
        <Link
          to="/trips"
          aria-label={`Autolensio ${t.brand.tagline}`}
          className="mx-3 mt-4 flex items-center gap-2.5 rounded-control px-2 py-2"
        >
          <LogoMark className="h-7 w-7 shrink-0" irisClassName="fill-band-signal" />
          <span className="leading-none">
            <Wordmark className="block text-[1.1875rem]" />
            <span className="mt-1 block font-display text-[0.8125rem] font-semibold text-band-signal">{t.brand.tagline}</span>
          </span>
        </Link>

        <nav aria-label={t.nav.label} className="mt-6 px-3">
          <ul className="space-y-0.5">
            <li>
              <NavLink to="/trips" className={sideNavClass}>
                {t.nav.trips}
                {isCarrier && <TripCount />}
              </NavLink>
            </li>
            <li>
              <NavLink to="/loads" className={sideNavClass}>
                {t.nav.loads}
                {isCarrier && <LoadCount />}
              </NavLink>
            </li>
            <li>
              <NavLink to="/profile" className={sideNavClass}>
                {t.nav.profile}
              </NavLink>
            </li>
          </ul>
        </nav>

        {isCarrier && <NextTrip />}

        <div className="mt-auto p-3 pt-6">
          <CompanyCard />
        </div>
      </aside>

      <header className="bg-band text-band-foreground lg:hidden">
        <div className="mx-auto flex h-14 max-w-[86rem] items-center justify-between gap-3 px-5 sm:px-8">
          <Link to="/trips" aria-label={`Autolensio ${t.brand.tagline}`} className="-ml-1 rounded-control px-1 py-2">
            <Logo onInk className="text-band-foreground" />
          </Link>
          <nav aria-label={t.nav.label} className="-mr-2 flex items-center min-[400px]:-mr-2.5">
            <NavLink to="/trips" className={topNavClass}>
              {t.nav.tripsShort}
            </NavLink>
            <NavLink to="/loads" className={topNavClass}>
              {t.nav.loads}
            </NavLink>
            <NavLink to="/profile" className={topNavClass}>
              {t.nav.profile}
            </NavLink>
          </nav>
        </div>
      </header>

      <main className="mx-auto w-full max-w-[86rem] px-5 pb-12 pt-7 sm:px-8 sm:pt-9 lg:px-10 lg:pt-10">{children}</main>
    </div>
  );
}
