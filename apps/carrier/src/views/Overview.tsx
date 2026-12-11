import { useMemo, useState } from "react"
import { AnimatePresence, motion } from "motion/react"
import NumberFlow from "@number-flow/react"
import { routeLabel, cityName, type Trip } from "@/data"
import { carsLabel, countdown, dayAt, dayNum, fmtDayWd, fmtToday, money, monthShort, spotsLabel, spotsWord, weekday } from "@/lib/format"
import { cn } from "@/lib/cn"
import { spotlight, useNow, useWarm, type View } from "@/hooks"
import { useStore } from "@/store"
import { useDerived } from "@/selectors"
import { RouteMap } from "@/map/RouteMap"
import { PageHeader } from "@/components/Shell"
import { Button, Money, Stepper } from "@/components/ui"
import { Deck, MiniDeck } from "@/components/Deck"
import { StopsLine } from "@/components/RouteBits"
import { RequestRow } from "@/components/RequestRow"

const rise = {
  initial: { opacity: 0, y: 16 },
  animate: { opacity: 1, y: 0 },
}
const riseT = (i: number) => ({ duration: 0.7, delay: 0.06 * i, ease: [0.22, 1, 0.36, 1] as const })

export function Overview({ go }: { go: (v: View) => void }) {
  const { state, dispatch } = useStore()
  const d = useDerived()
  const now = useNow(20_000)
  const warm = useWarm(250)
  const n = d.matched.length

  return (
    <div className="grid gap-8">
      <motion.div {...rise} transition={riseT(0)}>
        <PageHeader
          eyebrow={fmtToday()}
          title={
            <>
              <NumberFlow value={warm ? n : 0} />{" "}
              {n === 1 ? "заявка минава" : "заявки минават"} по твоите маршрути
            </>
          }
          sub={
            d.hottest ? (
              <>
                Най-голямо търсене има за курса <span className="font-semibold text-foreground">{routeLabel(d.hottest.trip.stops)}</span> на{" "}
                {fmtDayWd(d.hottest.trip.depart)}: {carsLabel(d.hottest.cars)} за {spotsLabel(d.hottest.trip.free)}.
              </>
            ) : (
              "Публикувай курс и заявките по маршрута ще се появят тук."
            )
          }
          actions={
            <Button size="lg" className="hidden lg:inline-flex" onClick={() => dispatch({ type: "composer", open: true })}>
              <span aria-hidden="true" className="text-xl leading-none">
                +
              </span>
              Публикувай свободни места
            </Button>
          }
        />
      </motion.div>

      <motion.div {...rise} transition={riseT(1)}>
        <KpiRail />
      </motion.div>

      <div className="grid gap-6 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <motion.div {...rise} transition={riseT(2)} className="min-w-0">
          <MapPanel />
        </motion.div>
        <motion.div {...rise} transition={riseT(3)} className="min-w-0">
          {d.upcoming[0] ? <NextTrip trip={d.upcoming[0]} demand={d.demandFor.get(d.upcoming[0].id) ?? 0} now={now} go={go} /> : null}
        </motion.div>
      </div>

      <div className="grid gap-6 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <motion.section {...rise} transition={riseT(4)} className="@container min-w-0 overflow-hidden rounded-lg border bg-card" aria-labelledby="new-req">
          <div className="flex items-center justify-between gap-4 border-b px-4 py-4 sm:px-5">
            <h2 id="new-req" className="display text-[1.375rem] font-bold">
              Нови заявки по маршрутите ти
            </h2>
            <a
              href="#requests"
              onClick={(e) => {
                e.preventDefault()
                go("requests")
              }}
              className="group inline-flex shrink-0 items-center gap-1 text-[0.9375rem] font-semibold text-primary"
            >
              <span className="rule-link">Всички заявки</span>
              <span aria-hidden="true" className="transition-transform duration-300 group-hover:translate-x-1">
                →
              </span>
            </a>
          </div>
          <ul>
            <AnimatePresence initial={false}>
              {d.matched.slice(0, 6).map((r) => (
                <RequestRow key={r.id} req={r} trip={d.upcoming.find((t) => t.id === d.tripOf.get(r.id))} now={now} compact />
              ))}
            </AnimatePresence>
          </ul>
        </motion.section>

        <motion.section {...rise} transition={riseT(5)} className="min-w-0" aria-labelledby="upcoming">
          <div className="flex items-center justify-between gap-4 pb-3">
            <h2 id="upcoming" className="display text-[1.375rem] font-bold">
              Предстоящи курсове
            </h2>
            <a
              href="#trips"
              onClick={(e) => {
                e.preventDefault()
                go("trips")
              }}
              className="group inline-flex items-center gap-1 text-[0.9375rem] font-semibold text-primary"
            >
              <span className="rule-link">Управлявай</span>
              <span aria-hidden="true" className="transition-transform duration-300 group-hover:translate-x-1">
                →
              </span>
            </a>
          </div>
          <ul className="grid gap-2">
            {d.upcoming.map((t) => (
              <li key={t.id}>
                <button
                  type="button"
                  onClick={() => go("trips")}
                  onPointerEnter={() => dispatch({ type: "hover", trip: t.id })}
                  onPointerLeave={() => dispatch({ type: "hover", trip: null })}
                  className={cn(
                    "group flex w-full items-center gap-4 rounded-lg border bg-card px-4 py-3 text-left transition-[border-color,transform] duration-300 hover:-translate-y-px hover:border-foreground/30",
                    !t.visible && "opacity-60",
                  )}
                >
                  <DateBlock offset={t.depart} />
                  <span className="min-w-0 flex-1">
                    <span className="block truncate font-semibold">{routeLabel(t.stops)}</span>
                    <span className="mt-0.5 block text-[0.875rem] text-muted-foreground">
                      {t.free ? spotsLabel(t.free) : "пълен"}
                      {(d.demandFor.get(t.id) ?? 0) > 0 && <span className="text-primary"> · {carsLabel(d.demandFor.get(t.id)!)} чакат</span>}
                    </span>
                  </span>
                  <MiniDeck free={t.free} capacity={t.capacity} />
                </button>
              </li>
            ))}
            <li>
              <button
                type="button"
                onClick={() => dispatch({ type: "composer", open: true })}
                className="group flex w-full items-center justify-center gap-2 rounded-lg border border-dashed border-primary/50 px-4 py-4 text-[0.9375rem] font-semibold text-primary transition-colors hover:border-primary hover:bg-primary/[0.04]"
              >
                <span aria-hidden="true" className="text-lg leading-none transition-transform duration-300 group-hover:rotate-90">
                  +
                </span>
                Нов курс със свободни места
              </button>
            </li>
          </ul>
          {d.transit[0] && <InTransit trip={d.transit[0]} />}
        </motion.section>
      </div>
    </div>
  )
}

export function DateBlock({ offset, className, tone = "paper" }: { offset: number; className?: string; tone?: "paper" | "ink" }) {
  return (
    <span className={cn("grid w-11 shrink-0 justify-items-center leading-none", className)}>
      <span className={cn("text-[0.6875rem] font-semibold", tone === "ink" ? "text-white/50" : "text-muted-foreground")}>{weekday(offset)}</span>
      <span className="figure mt-1 text-[1.5rem] font-bold">{dayNum(offset)}</span>
      <span className={cn("mt-0.5 text-[0.6875rem]", tone === "ink" ? "text-white/50" : "text-muted-foreground")}>{monthShort(offset)}</span>
    </span>
  )
}

function KpiRail() {
  const d = useDerived()
  const warm = useWarm(450)
  const { state } = useStore()
  const series = state.reveals7d
  const max = Math.max(...series)
  const takenPct = Math.round(d.fillRate * 100)

  return (
    <dl className="grid grid-cols-2 overflow-hidden rounded-lg border bg-card lg:grid-cols-4">
      <Kpi label="Стойност на заявките" sub="по цените, които предлагат" className="border-b lg:border-b-0">
        <Money value={warm ? d.matchedValue : 0} />
      </Kpi>
      <Kpi label="Нови за 24 часа" sub="заявки по твоите маршрути" className="border-b border-l lg:border-b-0">
        <NumberFlow value={warm ? d.new24h : 0} />
      </Kpi>
      <Kpi
        label="Свободни места"
        sub={`${takenPct}% запълване на ${d.upcoming.length} курса`}
        className="lg:border-l"
        aside={
          <span className="flex h-2 w-full overflow-hidden rounded-full bg-primary/15" aria-hidden="true">
            <motion.span className="h-full bg-foreground/80" initial={{ width: 0 }} animate={{ width: `${takenPct}%` }} transition={{ duration: 1, ease: [0.22, 1, 0.36, 1] }} />
          </span>
        }
      >
        <NumberFlow value={warm ? d.freeSpots : 0} />
      </Kpi>
      <Kpi
        label="Видели контакта ти"
        sub={
          <>
            автокъщи за 7 дни{" "}
            <span className="font-semibold text-primary">
              {d.revealsDelta >= 0 ? "+" : "−"}
              {Math.abs(d.revealsDelta)}
            </span>
          </>
        }
        className="border-l"
        aside={
          <span className="flex h-7 items-end gap-[3px]" aria-hidden="true">
            {series.map((v, i) => (
              <motion.span
                key={i}
                className={cn("w-full rounded-[2px]", i === series.length - 1 ? "bg-primary" : "bg-foreground/20")}
                initial={{ height: 0 }}
                animate={{ height: `${Math.max(12, (v / max) * 100)}%` }}
                transition={{ duration: 0.8, delay: 0.3 + i * 0.05, ease: [0.22, 1, 0.36, 1] }}
              />
            ))}
          </span>
        }
      >
        <NumberFlow value={warm ? d.reveals7d : 0} />
      </Kpi>
    </dl>
  )
}

function Kpi({ label, sub, children, aside, className }: { label: string; sub: React.ReactNode; children: React.ReactNode; aside?: React.ReactNode; className?: string }) {
  return (
    <div className={cn("flex min-w-0 flex-col px-4 py-4 sm:px-5", className)}>
      <dt className="eyebrow text-muted-foreground">{label}</dt>
      <div className="mt-3 flex items-end justify-between gap-3">
        <dd className="figure text-[clamp(1.75rem,2.6vw,2.375rem)] font-bold leading-none">{children}</dd>
        {aside && <div className="mb-1 w-[clamp(3.25rem,32%,7rem)] shrink-0">{aside}</div>}
      </div>
      <p className="mt-2.5 text-[0.8125rem] leading-snug text-muted-foreground">{sub}</p>
    </div>
  )
}

function MapPanel() {
  const { state, dispatch } = useStore()
  const d = useDerived()
  const [layers, setLayers] = useState({ trips: true, requests: true })
  const openReqs = useMemo(() => d.requests, [d.requests])

  return (
    <section
      onPointerMove={spotlight}
      className="relative isolate overflow-hidden rounded-lg bg-ink text-ink-foreground"
      aria-labelledby="map-title"
    >
      <div aria-hidden="true" className="grid-fine absolute inset-0 -z-10" />
      <div aria-hidden="true" className="grid-spotlight absolute inset-0 -z-10" />
      {/* corner registration ticks, as on the landing console */}
      <span aria-hidden="true" className="absolute left-0 top-0 h-3 w-px bg-signal" />
      <span aria-hidden="true" className="absolute left-0 top-0 h-px w-3 bg-signal" />

      <div className="flex flex-wrap items-center justify-between gap-3 px-4 pt-4 sm:px-5">
        <div className="flex items-center gap-3">
          <h2 id="map-title" className="display text-[1.375rem] font-bold text-white">
            Маршрути и заявки
          </h2>
          <span className="flex items-center gap-1.5 text-[0.8125rem] font-semibold text-white/60">
            <span className="pulse-dot h-1.5 w-1.5 rounded-full bg-signal" aria-hidden="true" />
            на живо
          </span>
        </div>
        <div className="flex items-center gap-1.5" role="group" aria-label="Слоеве на картата">
          <LayerToggle on={layers.trips} onClick={() => setLayers((l) => ({ ...l, trips: !l.trips }))} label="Моите курсове">
            <span className="h-[2px] w-4 rounded-full bg-signal" />
          </LayerToggle>
          <LayerToggle on={layers.requests} onClick={() => setLayers((l) => ({ ...l, requests: !l.requests }))} label="Заявки">
            <span className="h-2 w-2 rounded-full bg-white" />
          </LayerToggle>
        </div>
      </div>

      <RouteMap
        trips={d.mapTrips}
        requests={openReqs}
        tripOf={d.tripOf}
        hoverReq={state.hoverReq}
        selectedReq={null}
        hoverTrip={state.hoverTrip}
        layers={layers}
        onHoverReq={(id) => dispatch({ type: "hover", req: id })}
        onSelectReq={(id) => dispatch({ type: "select", id })}
        className="h-[clamp(17rem,min(34vw,calc(100vh_-_28rem)),27rem)] w-full"
      />

      <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-2 border-t border-white/10 px-4 py-3 text-[0.8125rem] text-white/55 sm:px-5">
        <span className="flex flex-wrap items-center gap-x-5 gap-y-1.5">
          <span className="flex items-center gap-2">
            <span className="h-2.5 w-2.5 rounded-full bg-white" /> заявка по курс
          </span>
          <span className="flex items-center gap-2">
            <span className="h-2.5 w-2.5 rounded-full bg-white/40" /> извън маршрута
          </span>
          <span className="flex items-center gap-2">
            <span className="h-2.5 w-2.5 rounded-full bg-signal shadow-[0_0_10px_2px_hsl(var(--signal)/0.7)]" /> на път
          </span>
        </span>
        <span className="hidden sm:inline">Посочи заявка, за да видиш маршрута ѝ</span>
      </div>
    </section>
  )
}

function LayerToggle({ on, onClick, label, children }: { on: boolean; onClick: () => void; label: string; children: React.ReactNode }) {
  return (
    <button
      type="button"
      aria-pressed={on}
      onClick={onClick}
      className={cn(
        "inline-flex h-9 items-center gap-2 rounded-md border px-2.5 text-[0.8125rem] font-semibold transition-colors",
        on ? "border-white/25 bg-white/[0.07] text-white" : "border-white/10 text-white/40 hover:text-white/70",
      )}
    >
      <span className={cn("flex items-center transition-opacity", !on && "opacity-30")}>{children}</span>
      {label}
    </button>
  )
}

function NextTrip({ trip, demand, now, go }: { trip: Trip; demand: number; now: number; go: (v: View) => void }) {
  const { dispatch } = useStore()
  const departAt = dayAt(trip.depart).getTime() + 7 * 3600_000

  return (
    <section
      className="flex h-full flex-col rounded-lg border bg-card"
      onPointerEnter={() => dispatch({ type: "hover", trip: trip.id })}
      onPointerLeave={() => dispatch({ type: "hover", trip: null })}
      aria-labelledby="next-trip"
    >
      <div className="px-4 pt-4 sm:px-5 sm:pt-5">
        <div className="flex items-center justify-between gap-3">
          <p className="eyebrow text-muted-foreground">Следващ курс</p>
          <p className="eyebrow text-primary">тръгва след {countdown(departAt - now)}</p>
        </div>
        <h2 id="next-trip" className="display mt-2 text-[1.75rem] font-bold">
          {routeLabel(trip.stops)}
        </h2>
        <p className="mt-1 text-[0.9375rem] text-muted-foreground">
          {fmtDayWd(trip.depart)} · пристига {fmtDayWd(trip.arrive)}
        </p>
        <StopsLine stops={trip.stops} className="mt-5" animate />
      </div>

      <div className="mt-4 border-t px-4 pb-1 pt-4 sm:px-5">
        <Deck free={trip.free} capacity={trip.capacity} />
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3 px-4 pb-4 sm:px-5">
        <div>
          <p className="font-semibold">{spotsWord(trip.free)[0].toUpperCase() + spotsWord(trip.free).slice(1)}</p>
          <p className="text-[0.8125rem] text-muted-foreground">видими за автокъщите</p>
        </div>
        <Stepper value={trip.free} max={trip.capacity} onChange={(v) => dispatch({ type: "setFree", id: trip.id, free: v })} label="Свободни места" />
      </div>

      <dl className="mt-auto grid grid-cols-3 border-t text-center">
        <div className="px-2 py-3">
          <dt className="text-[0.75rem] text-muted-foreground">на кола</dt>
          <dd className="figure mt-0.5 text-[1.125rem] font-bold">{trip.price ? money(trip.price) : "договаряне"}</dd>
        </div>
        <div className="border-l px-2 py-3">
          <dt className="text-[0.75rem] text-muted-foreground">видели контакта</dt>
          <dd className="figure mt-0.5 text-[1.125rem] font-bold">
            <NumberFlow value={trip.reveals} />
          </dd>
        </div>
        <div className="border-l px-2 py-3">
          <dt className="text-[0.75rem] text-muted-foreground">коли чакат</dt>
          <dd className="figure mt-0.5 text-[1.125rem] font-bold text-primary">
            <NumberFlow value={demand} />
          </dd>
        </div>
      </dl>
      <button
        type="button"
        onClick={() => {
          dispatch({ type: "tripFilter", id: trip.id })
          go("requests")
        }}
        className="group flex items-center justify-between gap-3 rounded-b-lg bg-ink px-4 py-3.5 text-left text-[0.9375rem] font-semibold text-ink-foreground transition-colors hover:bg-ink-raised sm:px-5"
      >
        <span>Заявки по този курс</span>
        <span aria-hidden="true" className="text-signal transition-transform duration-300 group-hover:translate-x-1">
          →
        </span>
      </button>
    </section>
  )
}

function InTransit({ trip }: { trip: Trip }) {
  return (
    <div className="mt-6 rounded-lg bg-ink p-4 text-ink-foreground sm:p-5">
      <div className="flex items-center justify-between gap-3">
        <p className="eyebrow flex items-center gap-2 text-signal">
          <span className="pulse-dot h-1.5 w-1.5 rounded-full bg-signal" aria-hidden="true" />
          На път
        </p>
        <p className="eyebrow text-white/50">пристига {fmtDayWd(trip.arrive)}</p>
      </div>
      <p className="mt-2 font-semibold">{routeLabel(trip.stops)}</p>
      <p className="text-[0.8125rem] text-white/55">
        {carsLabel(trip.capacity - trip.free)} на борда · следваща спирка {cityName(trip.stops[Math.min(trip.stops.length - 1, Math.floor((trip.progress ?? 0) * (trip.stops.length - 1)) + 1)])}
      </p>
      <StopsLine stops={trip.stops} tone="ink" progress={trip.progress} className="mt-4" />
    </div>
  )
}
