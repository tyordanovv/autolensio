import { useEffect, useState } from "react";
import { Outlet, useLocation, useNavigate } from "react-router-dom";
import { VerificationNotice } from "@/components/panels";
import { RouteLine } from "@/components/RouteRail";
import { PastTripCard, TripCard } from "@/components/TripCard";
import { ButtonLink, LoadError, Splash } from "@/components/ui";
import { isPast, todayIso } from "@/lib/dates";
import { useI18n } from "@/lib/i18n";
import { useMe } from "@/lib/profile";
import { carsWaitingByTrip, useLoads } from "@/lib/loads";
import { useTrips } from "@/lib/trips";
import { usePageTitle } from "@/lib/usePageTitle";

type View = "upcoming" | "past";

function EmptyTrips() {
  const { t } = useI18n();
  return (
    <div className="card p-5 sm:p-6">
      <h2 className="text-[1.5rem]">{t.trips.emptyTitle}</h2>
      <p className="mt-1.5 text-muted-foreground">{t.trips.emptyText}</p>
      <figure className="mt-5 rounded-control border border-dashed border-border px-4 pb-4 pt-3">
        <figcaption className="text-sm text-muted-foreground">{t.trips.example}</figcaption>
        <RouteLine
          className="mt-3 opacity-70"
          stops={[
            { countryCode: "BG", city: t.trips.exampleFrom },
            { countryCode: "DE", city: t.trips.exampleTo },
          ]}
        />
      </figure>
      <ButtonLink to="/trips/new" className="mt-6 hidden md:inline-flex">
        <span aria-hidden="true">+</span> {t.nav.newTrip}
      </ButtonLink>
    </div>
  );
}

/** Upcoming and finished trips side by side as a two-way switch, each with its count. */
function ViewSwitch({ view, onChange, counts }: { view: View; onChange: (view: View) => void; counts: Record<View, number> }) {
  const { t } = useI18n();
  const options: { value: View; label: string }[] = [
    { value: "upcoming", label: t.trips.upcoming },
    { value: "past", label: t.trips.pastTab },
  ];
  return (
    <div role="group" aria-label={t.trips.viewsLabel} className="segmented">
      {options.map((option) => (
        <button key={option.value} type="button" aria-pressed={view === option.value} onClick={() => onChange(option.value)}>
          {option.label}
          <span className="segmented-count">{counts[option.value]}</span>
        </button>
      ))}
    </div>
  );
}

/**
 * Моите курсове. The editor opens over this page as a child route (/trips/new, /trips/:id), so
 * the list stays where it was underneath and a saved trip glows in place when the panel closes.
 */
export default function Trips() {
  const { t } = useI18n();
  usePageTitle(t.trips.title);
  const trips = useTrips();
  const carsWaiting = carsWaitingByTrip(useLoads().data);
  const me = useMe();
  const location = useLocation();
  const navigate = useNavigate();
  const today = todayIso();
  const [view, setView] = useState<View>("upcoming");

  // The trip just saved in the editor glows once. Read it from history state, then drop it there
  // so going back or reloading does not replay it. The token changes on every save, so saving the
  // same trip twice glows twice.
  const [highlight, setHighlight] = useState<{ id: number; token: number } | null>(null);
  const savedId = (location.state as { highlight?: number } | null)?.highlight;
  useEffect(() => {
    if (savedId === undefined) return;
    setHighlight({ id: savedId, token: Date.now() });
    setView("upcoming");
    navigate(location.pathname, { replace: true, state: null });
  }, [savedId, location.pathname, navigate]);

  const all = trips.data ?? [];
  const upcoming = all.filter((trip) => !isPast(trip.departureDate, today));
  const past = all.filter((trip) => isPast(trip.departureDate, today)).reverse();

  return (
    <>
      <div className="page-enter pb-24 md:pb-0">
        <header className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4">
          <div className="max-w-[28rem]">
            <p className="text-sm text-muted-foreground">{t.trips.eyebrow}</p>
            <h1 className="page-title mt-1">{t.trips.title}</h1>
            <p className="mt-2 text-[0.9375rem] leading-relaxed text-muted-foreground">{t.trips.intro}</p>
          </div>
          <ButtonLink to="/trips/new" className="hidden md:inline-flex">
            <span aria-hidden="true">+</span> {t.nav.newTrip}
          </ButtonLink>
        </header>

        {trips.isPending ? (
          <Splash />
        ) : trips.isError ? (
          <div className="mt-6">
            <LoadError message={t.trips.loadFailed} onRetry={() => void trips.refetch()} />
          </div>
        ) : (
          <>
            <ViewSwitch view={view} onChange={setView} counts={{ upcoming: upcoming.length, past: past.length }} />
            <div className="mt-4">
              {view === "upcoming" ? (
                upcoming.length === 0 ? (
                  <EmptyTrips />
                ) : (
                  <ul className="space-y-4">
                    {upcoming.map((trip) => (
                      <li key={trip.id}>
                        <TripCard
                          trip={trip}
                          today={today}
                          highlight={highlight?.id === trip.id ? highlight.token : undefined}
                          carsWaiting={carsWaiting.get(trip.id)}
                        />
                      </li>
                    ))}
                  </ul>
                )
              ) : past.length === 0 ? (
                <p className="card p-5 text-muted-foreground">{t.trips.pastEmpty}</p>
              ) : (
                <ul className="space-y-3">
                  {past.map((trip) => (
                    <li key={trip.id}>
                      <PastTripCard trip={trip} />
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </>
        )}

        {me.data && !me.data.carrierVerified && (
          <div className="mt-10">
            <VerificationNotice />
          </div>
        )}
      </div>

      {/* Phones: the one action of this screen stays under the thumb. Outside the animated
          wrapper: a transformed ancestor would hold a fixed bar in place until the entrance ends. */}
      <div className="fixed inset-x-0 bottom-0 z-10 border-t border-border bg-background px-5 pb-[max(0.75rem,env(safe-area-inset-bottom))] pt-3 md:hidden">
        <ButtonLink to="/trips/new" block>
          <span aria-hidden="true">+</span> {t.nav.newTrip}
        </ButtonLink>
      </div>

      {/* The editor panel: /trips/new and /trips/:id. */}
      <Outlet />
    </>
  );
}
