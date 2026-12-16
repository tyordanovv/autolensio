import { useEffect, useMemo, useRef, useState } from "react";
import { cn } from "@/lib/cn";
import { formatDayShort } from "@/lib/dates";
import { arcPath, fitView, LAND_DOTS, locate, sampleArc, type Located, type Point } from "@/lib/geo";
import { useI18n } from "@/lib/i18n";
import { isOnMyRoutes, loadModels, type Load } from "@/lib/loads";
import { formatPrice } from "@/lib/price";
import { sortedStops, tripTitle } from "@/lib/route";
import type { Trip } from "@/lib/trips";

/*
 * "Откъде тръгват", the map beside Заявки, drawn like the carrier demo's: dotted land on the ink
 * band, the carrier's own trips as blue arcs through their stops (the land under them lit), a pin
 * at every load's pickup city: blue when it fits one of the carrier's trips, grey when it doesn't.
 * Pointing at a row or a pin draws that load's way from pickup to delivery, with a small card.
 *
 * It is a picture of the list beside it, so the SVG is hidden from screen readers: every load on
 * it is also a row in the list, and the rows are what the keyboard reaches.
 */

/** Map units per CSS pixel, from the drawing's real width, so text and pins keep their size. */
function useUnitsPerPixel(viewWidth: number) {
  const ref = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(420);
  useEffect(() => {
    const element = ref.current;
    if (!element || typeof ResizeObserver === "undefined") return;
    const observer = new ResizeObserver(([entry]) => setWidth(entry.contentRect.width || 420));
    observer.observe(element);
    return () => observer.disconnect();
  }, []);
  return { ref, u: viewWidth / Math.max(width, 1) };
}

interface TripLine {
  trip: Trip;
  points: Located[];
  path: string;
  cities: { point: Located; city: string }[];
}

interface Pin {
  load: Load;
  from: Located;
  to: Located;
  /** The pin itself, moved a little when several loads leave from one city. */
  at: Point;
}

/** The land dots within this distance of a trip's arc are lit: the carrier's corridor. */
const CORRIDOR = 15;

export function LoadsMap({
  trips,
  loads,
  activeId = null,
  onHover,
  onSelect,
  aspect = 1.2,
  tooltip = true,
  className,
}: {
  /** The trips to draw: the carrier's upcoming, active ones with free spots. */
  trips: readonly Trip[];
  loads: readonly Load[];
  /** The load being pointed at (a row or a pin) or opened. */
  activeId?: number | null;
  onHover?: (id: number | null) => void;
  onSelect?: (id: number) => void;
  /** Width over height. */
  aspect?: number;
  tooltip?: boolean;
  className?: string;
}) {
  const { t, locale } = useI18n();

  const lines = useMemo<TripLine[]>(
    () =>
      trips.map((trip) => {
        const stops = sortedStops(trip);
        const points = stops.map((stop) => locate(stop.countryCode, stop.city));
        return { trip, points, path: arcPath(points), cities: stops.map((stop, i) => ({ point: points[i], city: stop.city })) };
      }),
    [trips],
  );

  const pins = useMemo<Pin[]>(() => {
    const located = loads.map((load) => ({
      load,
      from: locate(load.fromCountry, load.fromCity),
      to: locate(load.toCountry, load.toCity),
    }));
    // Several loads from one city: spread their pins on a small ring so each can be pointed at.
    const groups = new Map<string, number[]>();
    located.forEach((pin, i) => {
      const key = `${Math.round(pin.from.x)}|${Math.round(pin.from.y)}`;
      groups.set(key, [...(groups.get(key) ?? []), i]);
    });
    return located.map((pin, i) => {
      const group = groups.get(`${Math.round(pin.from.x)}|${Math.round(pin.from.y)}`) ?? [i];
      if (group.length === 1) return { ...pin, at: pin.from };
      const angle = (group.indexOf(i) / group.length) * Math.PI * 2 - Math.PI / 2;
      return { ...pin, at: { x: pin.from.x + Math.cos(angle) * 5, y: pin.from.y + Math.sin(angle) * 5 } };
    });
  }, [loads]);

  const view = useMemo(
    () => fitView([...lines.flatMap((line) => line.points), ...pins.flatMap((pin) => [pin.from, pin.to])], aspect),
    [lines, pins, aspect],
  );
  const { ref, u } = useUnitsPerPixel(view.w);

  const { plain, lit } = useMemo(() => {
    const samples = lines.flatMap((line) => sampleArc(line.points));
    const inView = LAND_DOTS.filter(
      (d) => d.x >= view.x - 4 && d.x <= view.x + view.w + 4 && d.y >= view.y - 4 && d.y <= view.y + view.h + 4,
    );
    const near = (d: Point) => samples.some((s) => (s.x - d.x) ** 2 + (s.y - d.y) ** 2 < CORRIDOR * CORRIDOR);
    const litDots: Point[] = [];
    const plainDots: Point[] = [];
    for (const dot of inView) (near(dot) ? litDots : plainDots).push(dot);
    return { plain: plainDots, lit: litDots };
  }, [lines, view]);

  const active = pins.find((pin) => pin.load.id === activeId) ?? null;
  const activeTrips = new Set(active?.load.matchingTripIds ?? []);
  const tripsById = new Map(trips.map((trip) => [trip.id, trip]));
  const activeTrip = active ? tripsById.get(active.load.matchingTripIds[0]) : undefined;

  // Each city on a trip is named once, however many trips pass it, and not at all where the load
  // pointed at starts or ends: that one is named in white below.
  const labels = new Map<string, { point: Point; city: string }>();
  const nearActiveEnd = (p: Point) =>
    active !== null && [active.from, active.to].some((end) => Math.hypot(end.x - p.x, end.y - p.y) < 8);
  for (const line of lines) {
    for (const { point, city } of line.cities) {
      if (!nearActiveEnd(point)) labels.set(`${Math.round(point.x / 6)}|${Math.round(point.y / 6)}`, { point, city });
    }
  }

  const percent = (p: Point) => ({ left: ((p.x - view.x) / view.w) * 100, top: ((p.y - view.y) / view.h) * 100 });
  const card = active && tooltip ? percent(active.at) : null;

  return (
    <div ref={ref} className={cn("relative", className)} style={{ aspectRatio: String(aspect) }}>
      <svg
        viewBox={`${view.x.toFixed(1)} ${view.y.toFixed(1)} ${view.w.toFixed(1)} ${view.h.toFixed(1)}`}
        className="absolute inset-0 h-full w-full"
        aria-hidden="true"
        focusable="false"
        onMouseLeave={() => onHover?.(null)}
      >
        <g className="fill-band-foreground/[0.14]">
          {plain.map((d, i) => (
            <circle key={i} cx={d.x} cy={d.y} r={1.25} />
          ))}
        </g>
        <g className="fill-band-signal/55">
          {lit.map((d, i) => (
            <circle key={i} cx={d.x} cy={d.y} r={1.4} />
          ))}
        </g>

        {/* The carrier's trips: a soft glow under a thin line. */}
        {lines.map(({ trip, path }) => {
          const dim = active !== null && !activeTrips.has(trip.id);
          return (
            <g key={trip.id} className={cn("transition-opacity duration-normal ease-out", dim && "opacity-35")}>
              <path d={path} fill="none" className="stroke-band-signal/25" strokeWidth={6 * u} strokeLinecap="round" />
              <path d={path} fill="none" className="stroke-band-signal" strokeWidth={1.75 * u} strokeLinecap="round" />
            </g>
          );
        })}
        {lines.flatMap(({ trip, points }) =>
          points.map((p, i) => (
            <circle
              key={`${trip.id}-${i}`}
              cx={p.x}
              cy={p.y}
              r={(i === points.length - 1 ? 3.5 : 2.6) * u}
              className={i === points.length - 1 ? "fill-band-signal" : "fill-band stroke-band-signal"}
              strokeWidth={1.4 * u}
            />
          )),
        )}
        <g className="fill-band-muted font-display" style={{ fontSize: 10.5 * u, fontWeight: 600 }}>
          {[...labels.values()].map(({ point, city }) => (
            <text key={`${city}-${point.x}`} x={point.x + 5 * u} y={point.y - 5 * u}>
              {city}
            </text>
          ))}
        </g>

        {/* Pins: other loads first, so the ones on the carrier's trips sit on top. */}
        {[...pins]
          .sort((a, b) => Number(isOnMyRoutes(a.load)) - Number(isOnMyRoutes(b.load)))
          .map((pin) => {
            const mine = isOnMyRoutes(pin.load);
            const isActive = pin.load.id === activeId;
            return (
              <g
                key={pin.load.id}
                className={cn(onSelect && "cursor-pointer")}
                onMouseEnter={() => onHover?.(pin.load.id)}
                onClick={() => onSelect?.(pin.load.id)}
              >
                <circle cx={pin.at.x} cy={pin.at.y} r={9 * u} fill="transparent" />
                <circle
                  cx={pin.at.x}
                  cy={pin.at.y}
                  r={(isActive ? 6.5 : 5) * u}
                  fill="none"
                  strokeWidth={1.3 * u}
                  className={mine ? "stroke-band-signal" : "stroke-band-muted/60"}
                />
                <circle
                  cx={pin.at.x}
                  cy={pin.at.y}
                  r={(isActive ? 3.2 : 2.4) * u}
                  className={isActive ? "fill-band-foreground" : mine ? "fill-band-signal" : "fill-band-muted/70"}
                />
              </g>
            );
          })}

        {/* The load pointed at: its way from pickup to delivery. */}
        {active && (
          <g className="pointer-events-none">
            <path
              d={arcPath([active.from, active.to], 0.22)}
              fill="none"
              className="route-flow stroke-band-foreground"
              strokeWidth={1.5 * u}
              strokeDasharray={`${5 * u} ${4 * u}`}
              strokeLinecap="round"
            />
            <circle cx={active.to.x} cy={active.to.y} r={6.5 * u} fill="none" className="stroke-band-foreground" strokeWidth={1.4 * u} />
            <circle cx={active.to.x} cy={active.to.y} r={3 * u} className="fill-band-foreground" />
            <g className="fill-band-foreground font-display" style={{ fontSize: 11.5 * u, fontWeight: 650 }}>
              <text x={active.from.x + 8 * u} y={active.from.y + 14 * u}>
                {active.load.fromCity}
              </text>
              <text x={active.to.x + 8 * u} y={active.to.y + 14 * u}>
                {active.load.toCity}
              </text>
            </g>
          </g>
        )}
      </svg>

      {card && active && (
        <div
          className="pointer-events-none absolute z-10 w-[15rem] rounded-control border border-band-foreground/15 bg-band/95 px-3 py-2.5 text-band-foreground"
          style={{
            // Centred on the pin, but never past the map's edges (the card is 15rem wide).
            left: `clamp(0.5rem, calc(${card.left}% - 7.5rem), calc(100% - 15.5rem))`,
            top: `${card.top}%`,
            transform: card.top > 45 ? "translateY(calc(-100% - 14px))" : "translateY(14px)",
          }}
        >
          <p className="truncate font-display text-[0.9375rem] font-semibold leading-tight">{loadModels(active.load)}</p>
          <p className="mt-1 flex items-baseline gap-2 text-[0.8125rem] text-band-muted">
            <span className="truncate">
              {active.load.fromCity} → {active.load.toCity}
            </span>
            {active.load.pricePerCar !== null && (
              <span className="figure text-[0.9375rem] text-band-foreground">{formatPrice(active.load.pricePerCar, locale)}</span>
            )}
          </p>
          <p className={cn("mt-1 text-[0.8125rem]", activeTrip ? "text-band-signal" : "text-band-muted")}>
            {activeTrip
              ? t.loads.onTripShort(`${tripTitle(activeTrip)}, ${formatDayShort(activeTrip.departureDate, locale)}`)
              : t.loads.offRoute}
          </p>
        </div>
      )}
    </div>
  );
}
