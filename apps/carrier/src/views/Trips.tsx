import { useEffect, useRef, useState } from "react"
import { AnimatePresence, motion } from "motion/react"
import NumberFlow from "@number-flow/react"
import { routeLabel, type Trip } from "@/data"
import { carsLabel, countdown, dayAt, fmtDayWd, money, spotsLabel } from "@/lib/format"
import { cn } from "@/lib/cn"
import { useNow, type View } from "@/hooks"
import { useStore } from "@/store"
import { useDerived } from "@/selectors"
import { PageHeader } from "@/components/Shell"
import { Button, Segmented, Stepper, Switch } from "@/components/ui"
import { Deck } from "@/components/Deck"
import { StopsLine } from "@/components/RouteBits"
import { DateBlock } from "./Overview"

type Tab = "upcoming" | "transit" | "done"

export function Trips({ go }: { go: (v: View) => void }) {
  const { dispatch } = useStore()
  const d = useDerived()
  const [tab, setTab] = useState<Tab>("upcoming")
  const now = useNow(30_000)
  const list = tab === "upcoming" ? d.upcoming : tab === "transit" ? d.transit : d.done

  return (
    <div className="grid gap-7">
      <PageHeader
        eyebrow="Свободни места"
        title="Моите курсове"
        sub="Всяко свободно място се вижда от автокъщите в търсенето по маршрут. Товариш кола? Свали едно място и списъкът им се обновява веднага."
        actions={
          <Button size="lg" className="hidden lg:inline-flex" onClick={() => dispatch({ type: "composer", open: true })}>
            <span aria-hidden="true" className="text-xl leading-none">
              +
            </span>
            Публикувай свободни места
          </Button>
        }
      />

      <Segmented
        id="trip-tab"
        value={tab}
        onChange={setTab}
        options={[
          { id: "upcoming", label: "Предстоящи", count: d.upcoming.length },
          { id: "transit", label: "На път", count: d.transit.length },
          { id: "done", label: "Приключили", count: d.done.length },
        ]}
        className="justify-self-start"
      />

      <ul className="grid gap-4">
        <AnimatePresence initial={false} mode="popLayout">
          {list.map((t, i) => (
            <motion.li
              key={t.id}
              layout="position"
              initial={{ opacity: 0, y: 14 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.98 }}
              transition={{ duration: 0.5, delay: t.fresh ? 0.15 : i * 0.05, ease: [0.22, 1, 0.36, 1] }}
            >
              <TripCard trip={t} demand={d.demandFor.get(t.id) ?? 0} now={now} go={go} />
            </motion.li>
          ))}
        </AnimatePresence>
      </ul>
    </div>
  )
}

function TripCard({ trip, demand, now, go }: { trip: Trip; demand: number; now: number; go: (v: View) => void }) {
  const { dispatch } = useStore()
  const upcoming = trip.status === "upcoming"
  const transit = trip.status === "transit"
  const done = trip.status === "done"
  const departAt = dayAt(trip.depart).getTime() + 7 * 3600_000
  const ref = useRef<HTMLDivElement>(null)
  const [confirm, setConfirm] = useState(false)

  useEffect(() => {
    if (trip.fresh) ref.current?.scrollIntoView({ behavior: "smooth", block: "center" })
  }, [trip.fresh])

  return (
    <div
      ref={ref}
      onPointerEnter={() => dispatch({ type: "hover", trip: trip.id })}
      onPointerLeave={() => dispatch({ type: "hover", trip: null })}
      className={cn(
        "relative overflow-hidden rounded-lg border bg-card transition-[border-color,box-shadow] duration-500",
        trip.fresh && "border-primary shadow-[0_0_0_3px_hsl(var(--primary)/0.15)]",
        done && "bg-card/60",
      )}
    >
      {trip.fresh && (
        <motion.span
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-primary/10"
          initial={{ opacity: 1 }}
          animate={{ opacity: 0 }}
          transition={{ duration: 2.4, delay: 0.5 }}
        />
      )}
      <div className="grid gap-x-8 gap-y-5 p-4 sm:p-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,22rem)]">
        <div className="min-w-0">
          <div className="flex items-start gap-4">
            <DateBlock offset={trip.depart} className="pt-0.5" />
            <div className="min-w-0 flex-1">
              <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                <h2 className="display text-[1.5rem] font-bold sm:text-[1.75rem]">{routeLabel(trip.stops)}</h2>
                {trip.fresh && <span className="tag border-primary bg-primary text-primary-foreground">току-що публикуван</span>}
                {transit && (
                  <span className="tag border-primary text-primary">
                    <span className="pulse-dot h-1.5 w-1.5 rounded-full bg-primary" /> на път
                  </span>
                )}
                {done && <span className="tag text-muted-foreground">приключил</span>}
                {upcoming && !trip.visible && <span className="tag text-muted-foreground">скрит</span>}
              </div>
              <p className="mt-1 text-[0.9375rem] text-muted-foreground">
                {upcoming && (
                  <>
                    Тръгва {fmtDayWd(trip.depart)}, след <span className="font-semibold text-foreground">{countdown(departAt - now)}</span>
                  </>
                )}
                {transit && <>Тръгна {fmtDayWd(trip.depart)} · пристига {fmtDayWd(trip.arrive)}</>}
                {done && (
                  <>
                    {fmtDayWd(trip.depart)} – {fmtDayWd(trip.arrive)} · {carsLabel(trip.capacity - trip.free)} превозени
                  </>
                )}
              </p>
            </div>
          </div>

          <StopsLine stops={trip.stops} progress={transit ? trip.progress : undefined} className="mt-6 max-w-[40rem]" animate={!!trip.fresh} />

          <div className="mt-5 flex flex-wrap items-center gap-x-6 gap-y-2 text-[0.9375rem]">
            <span>
              <span className="figure text-[1.25rem] font-bold">{trip.price ? money(trip.price) : "по договаряне"}</span>
              {trip.price && <span className="text-muted-foreground"> на кола</span>}
            </span>
            {trip.options.map((o) => (
              <span key={o} className="text-[0.875rem] text-muted-foreground">
                {o}
              </span>
            ))}
          </div>
        </div>

        <div className={cn("min-w-0 rounded-md p-3 sm:p-4", done ? "bg-muted/60" : "bg-muted")}>
          <Deck free={trip.free} capacity={trip.capacity} className={cn(done && "opacity-60")} />
          {upcoming ? (
            <div className="mt-3 flex items-center justify-between gap-3">
              <div>
                <p className="font-semibold">{trip.free === 0 ? "Пълен" : "Свободни места"}</p>
                <p className="text-[0.8125rem] text-muted-foreground">от {trip.capacity} на автовоза</p>
              </div>
              <Stepper value={trip.free} max={trip.capacity} onChange={(v) => dispatch({ type: "setFree", id: trip.id, free: v })} label={`Свободни места, ${routeLabel(trip.stops)}`} />
            </div>
          ) : (
            <p className="mt-3 text-[0.875rem] text-muted-foreground">{transit ? `${carsLabel(trip.capacity - trip.free)} на борда` : "Курсът е затворен"}</p>
          )}
        </div>
      </div>

      {/* footer: demand signals + actions */}
      <div className="flex flex-wrap items-center justify-between gap-x-6 gap-y-3 border-t px-4 py-3 sm:px-6">
        <dl className="flex flex-wrap items-center gap-x-6 gap-y-1.5 text-[0.875rem]">
          <div className="flex items-baseline gap-1.5">
            <dd className="figure text-[1.125rem] font-bold">
              <NumberFlow value={trip.reveals} />
            </dd>
            <dt className="text-muted-foreground">{trip.reveals === 1 ? "автокъща видя контакта" : "автокъщи видяха контакта"}</dt>
          </div>
          <div className="flex items-baseline gap-1.5">
            <dd className="figure text-[1.125rem] font-bold">
              <NumberFlow value={trip.offers} />
            </dd>
            <dt className="text-muted-foreground">{trip.offers === 1 ? "изпратена оферта" : "изпратени оферти"}</dt>
          </div>
          {upcoming && (
            <div className="flex items-baseline gap-1.5">
              <dd className="figure text-[1.125rem] font-bold text-primary">
                <NumberFlow value={demand} />
              </dd>
              <dt className="text-muted-foreground">{demand === 1 ? "кола чака по маршрута" : "коли чакат по маршрута"}</dt>
            </div>
          )}
        </dl>
        {upcoming && (
          <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
            <span className="flex items-center gap-2 text-[0.875rem]">
              <Switch on={trip.visible} onChange={() => dispatch({ type: "toggleVisible", id: trip.id })} label="Видим за автокъщите" />
              <span className={cn(!trip.visible && "text-muted-foreground")}>видим</span>
            </span>
            {demand > 0 && (
              <Button
                size="sm"
                variant="outline"
                onClick={() => {
                  dispatch({ type: "tripFilter", id: trip.id })
                  go("requests")
                }}
              >
                Заявки по курса →
              </Button>
            )}
            <AnimatePresence mode="wait" initial={false}>
              {confirm ? (
                <motion.span key="c" initial={{ opacity: 0, x: 8 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0 }} className="flex items-center gap-1">
                  <Button size="sm" variant="ghost" onClick={() => setConfirm(false)}>
                    Не
                  </Button>
                  <Button
                    size="sm"
                    variant="ink"
                    onClick={() => {
                      dispatch({ type: "removeTrip", id: trip.id })
                      dispatch({ type: "toast", toast: { title: "Курсът е изтрит", body: `${routeLabel(trip.stops)} вече не се вижда от автокъщите.` } })
                    }}
                  >
                    Изтрий курса
                  </Button>
                </motion.span>
              ) : (
                <motion.span key="d" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}>
                  <Button size="sm" variant="ghost" onClick={() => setConfirm(true)}>
                    Изтрий
                  </Button>
                </motion.span>
              )}
            </AnimatePresence>
          </div>
        )}
      </div>
    </div>
  )
}
