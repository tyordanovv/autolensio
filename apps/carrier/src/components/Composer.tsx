import { useMemo, useRef, useState } from "react"
import { AnimatePresence, motion } from "motion/react"
import NumberFlow from "@number-flow/react"
import { CITIES } from "@/geo-data"
import { cityName, fitsTrip, routeMatches, TRIP_OPTIONS, type CityId, type Trip } from "@/data"
import { carsLabel, dayNum, fmtDayWd, money, monthShort, requestsWord, spotsLabel, weekday } from "@/lib/format"
import { cn } from "@/lib/cn"
import { nextTripId, useStore } from "@/store"
import { Sheet, SheetHeader } from "./Sheet"
import { Button, Stepper, Switch, Verified } from "./ui"
import { Deck, MiniDeck } from "./Deck"
import { MiniRouteMap } from "./MiniRouteMap"

const COUNTRIES: [string, string][] = [
  ["BG", "България"],
  ["DE", "Германия"],
  ["NL", "Нидерландия"],
  ["BE", "Белгия"],
  ["AT", "Австрия"],
  ["IT", "Италия"],
  ["FR", "Франция"],
  ["HU", "Унгария"],
  ["RS", "Сърбия"],
  ["HR", "Хърватия"],
]

const CITY_IDS = Object.keys(CITIES) as CityId[]
const DAYS = Array.from({ length: 21 }, (_, i) => i + 1)

export function Composer({ onPublished }: { onPublished: (trip: Trip) => void }) {
  const { state, dispatch } = useStore()
  return (
    <Sheet open={state.composerOpen} onClose={() => dispatch({ type: "composer", open: false })} label="Публикувай свободни места" wide>
      <ComposerBody onPublished={onPublished} />
    </Sheet>
  )
}

function ComposerBody({ onPublished }: { onPublished: (trip: Trip) => void }) {
  const { state, dispatch } = useStore()
  const seq = useRef(3)
  const [route, setRoute] = useState<{ k: number; c: CityId }[]>([
    { k: 1, c: "stuttgart" },
    { k: 2, c: "munich" },
    { k: 3, c: "sofia" },
  ])
  const stops = useMemo(() => route.map((r) => r.c), [route])
  const [depart, setDepart] = useState(5)
  const [free, setFree] = useState(6)
  const [price, setPrice] = useState("620")
  const [negotiable, setNegotiable] = useState(false)
  const [options, setOptions] = useState<string[]>(["CMR застраховка"])
  const [phase, setPhase] = useState<"edit" | "publishing">("edit")
  const capacity = 8
  const close = () => dispatch({ type: "composer", open: false })

  const valid = stops.length >= 2 && stops.every((s, i) => i === 0 || s !== stops[i - 1]) && stops[0] !== stops[stops.length - 1]

  // Requests already waiting on this route around this date
  const waiting = useMemo(
    () =>
      state.requests.filter(
        (r) => r.status === "open" && fitsTrip(r, { status: "upcoming", stops, depart }),
      ),
    [state.requests, stops, depart],
  )
  const waitingCars = waiting.reduce((s, r) => s + r.qty, 0)
  const budgets = state.requests.filter((r) => r.budget && routeMatches(stops, r.from, r.to)).map((r) => r.budget!)
  const lo = budgets.length ? Math.min(...budgets) : 0
  const hi = budgets.length ? Math.max(...budgets) : 0

  const setStop = (i: number, c: CityId) => setRoute((s) => s.map((x, j) => (j === i ? { ...x, c } : x)))
  const addStop = () =>
    setRoute((s) => {
      const used = new Set(s.map((x) => x.c))
      const pick = (["vienna", "frankfurt", "belgrade", "budapest", "salzburg"] as CityId[]).find((c) => !used.has(c)) ?? "vienna"
      return [...s.slice(0, -1), { k: ++seq.current, c: pick }, s[s.length - 1]]
    })
  const removeStop = (i: number) => setRoute((s) => s.filter((_, j) => j !== i))
  const toggleOption = (o: string) => setOptions((x) => (x.includes(o) ? x.filter((y) => y !== o) : [...x, o]))

  const publish = () => {
    if (!valid) return
    setPhase("publishing")
    window.setTimeout(() => {
      const trip: Trip = {
        id: nextTripId(state.trips),
        stops,
        depart,
        arrive: depart + Math.max(2, stops.length - 1),
        capacity,
        free,
        price: negotiable ? null : Number(price) || null,
        reveals: 0,
        offers: 0,
        status: "upcoming",
        visible: true,
        options,
        createdAt: Date.now(),
        fresh: true,
      }
      dispatch({ type: "addTrips", trips: [trip] })
      dispatch({ type: "composer", open: false })
      dispatch({
        type: "toast",
        toast: {
          title: "Курсът е публикуван",
          body: waiting.length
            ? `Автокъщите вече го виждат. ${waiting.length} ${requestsWord(waiting.length)} чакат по този маршрут.`
            : "Автокъщите вече го виждат в търсенето.",
          tone: "success",
          action: waiting.length ? { label: "Виж съвпадащите заявки", act: { type: "tripFilter", id: trip.id } } : undefined,
        },
      })
      onPublished(trip)
      window.setTimeout(() => dispatch({ type: "unfresh", id: trip.id }), 6000)
    }, 900)
  }

  return (
    <>
      <SheetHeader eyebrow="Нов курс" title="Публикувай свободни места" onClose={close}>
        <p className="mt-2 max-w-[30rem] text-[0.9375rem] text-muted-foreground">
          Маршрут, дата и колко коли събираш още. Автокъщите по маршрута те намират сами и виждат контакта ти.
        </p>
      </SheetHeader>

      <div className="thin-scroll flex-1 overflow-y-auto">
        {/* 1 · route */}
        <section className="grid gap-6 border-b px-5 py-6 sm:px-7 md:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
          <div>
            <h3 className="eyebrow text-muted-foreground">Маршрут</h3>
            <ol className="relative mt-3">
              <span aria-hidden="true" className="absolute bottom-6 left-[9px] top-6 w-px bg-foreground/15" />
              <AnimatePresence initial={false}>
                {route.map(({ k, c: s }, i) => {
                  const first = i === 0
                  const last = i === route.length - 1
                  return (
                    <motion.li
                      key={k}
                      layout
                      initial={{ opacity: 0, height: 0 }}
                      animate={{ opacity: 1, height: "auto" }}
                      exit={{ opacity: 0, height: 0 }}
                      transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
                      className="relative"
                    >
                      <div className="flex items-center gap-3 py-1.5">
                        <span
                          aria-hidden="true"
                          className={cn(
                            "relative z-10 shrink-0 rounded-full",
                            last ? "h-[19px] w-[19px] bg-primary" : first ? "h-[19px] w-[19px] border-[3px] border-foreground bg-background" : "mx-[4px] h-[11px] w-[11px] bg-foreground/55",
                          )}
                        />
                        <div className="min-w-0 flex-1">
                          <label htmlFor={`stop-${i}`} className="sr-only">
                            {first ? "Тръгване" : last ? "Дестинация" : `Спирка ${i}`}
                          </label>
                          <CitySelect id={`stop-${i}`} value={s} onChange={(c) => setStop(i, c)} hint={first ? "Тръгване" : last ? "Дестинация" : "Спирка"} />
                        </div>
                        {!first && !last && (
                          <button
                            type="button"
                            onClick={() => removeStop(i)}
                            className="grid h-11 w-11 shrink-0 place-items-center rounded-md text-xl text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
                            aria-label={`Махни ${cityName(s)}`}
                          >
                            ×
                          </button>
                        )}
                      </div>
                    </motion.li>
                  )
                })}
              </AnimatePresence>
            </ol>
            {stops.length < 6 && (
              <button
                type="button"
                onClick={addStop}
                className="group ml-8 mt-1 inline-flex h-10 items-center gap-1.5 text-[0.9375rem] font-semibold text-primary"
              >
                <span aria-hidden="true" className="text-lg leading-none transition-transform duration-300 group-hover:rotate-90">
                  +
                </span>
                <span className="rule-link">Добави спирка по пътя</span>
              </button>
            )}
            {!valid && <p className="mt-2 text-[0.875rem] text-[hsl(0_72%_46%)]">Началото и краят трябва да са различни градове.</p>}
          </div>
          <div className="relative self-start overflow-hidden rounded-lg bg-ink p-3">
            <div aria-hidden="true" className="grid-fine absolute inset-0" />
            <MiniRouteMap stops={stops} className="relative" />
            <p className="eyebrow relative mt-2 px-1 text-white/55">
              Виждат те автокъщите по целия маршрут, и тези по пътя
            </p>
          </div>
        </section>

        {/* 2 · date */}
        <section className="border-b py-6">
          <h3 className="eyebrow px-5 text-muted-foreground sm:px-7">Дата на тръгване</h3>
          <div className="no-scrollbar mt-3 flex snap-x scroll-px-5 gap-1.5 overflow-x-auto px-5 pb-1 sm:scroll-px-7 sm:px-7" role="radiogroup" aria-label="Дата на тръгване">
            {DAYS.map((d) => {
              const on = d === depart
              const weekend = ["сб", "нд"].includes(weekday(d))
              return (
                <button
                  key={d}
                  type="button"
                  role="radio"
                  aria-checked={on}
                  onClick={() => setDepart(d)}
                  className={cn(
                    "relative isolate flex h-[4.5rem] w-[3.25rem] shrink-0 snap-start flex-col items-center justify-center rounded-md border transition-colors",
                    on ? "border-transparent text-background" : "hover:border-foreground/35",
                    weekend && !on && "bg-muted/70",
                  )}
                >
                  {on && <motion.span layoutId="date-pill" className="absolute inset-0 -z-10 rounded-md bg-foreground" transition={{ type: "spring", stiffness: 500, damping: 38 }} />}
                  <span className={cn("text-[0.75rem] font-semibold", on ? "text-background/70" : "text-muted-foreground")}>{weekday(d)}</span>
                  <span className="figure text-[1.375rem] font-bold leading-none">{dayNum(d)}</span>
                  <span className={cn("text-[0.6875rem]", on ? "text-background/70" : "text-muted-foreground")}>{monthShort(d)}</span>
                </button>
              )
            })}
          </div>
        </section>

        {/* 3 · free spots */}
        <section className="border-b px-5 py-6 sm:px-7">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <h3 className="eyebrow text-muted-foreground">Свободни места</h3>
              <p className="mt-1 text-[0.875rem] text-muted-foreground">Докосни място на автовоза или ползвай бутоните</p>
            </div>
            <Stepper value={free} max={capacity} min={1} onChange={setFree} label="Свободни места" />
          </div>
          <Deck
            free={free}
            capacity={capacity}
            interactive
            onSlot={(k) => {
              const taken = capacity - free
              const next = k < taken ? capacity - k : capacity - (k + 1)
              setFree(Math.max(1, Math.min(capacity, next)))
            }}
            className="mx-auto mt-4 max-w-[30rem]"
          />
        </section>

        {/* 4 · price + options */}
        <section className="grid gap-6 border-b px-5 py-6 sm:px-7 md:grid-cols-2">
          <div>
            <label htmlFor="trip-price" className="eyebrow block text-muted-foreground">
              Цена на кола
            </label>
            <div className="mt-2.5 flex items-center gap-3">
              <div className={cn("relative transition-opacity", negotiable && "pointer-events-none opacity-35")}>
                <input
                  id="trip-price"
                  inputMode="numeric"
                  value={price}
                  disabled={negotiable}
                  onChange={(e) => setPrice(e.target.value.replace(/[^\d]/g, "").slice(0, 5))}
                  className="figure h-12 w-32 rounded-md border bg-card pl-4 pr-9 text-[1.375rem] font-bold outline-none transition-colors focus:border-primary"
                />
                <span className="figure pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[1.125rem] font-bold text-muted-foreground">€</span>
              </div>
              <span className="flex items-center gap-2 text-[0.9375rem]">
                <Switch on={negotiable} onChange={setNegotiable} label="По договаряне" />
                по договаряне
              </span>
            </div>
            {budgets.length > 1 && (
              <p className="mt-2.5 text-[0.875rem] text-muted-foreground">
                Заявките по маршрута предлагат <span className="figure font-bold text-foreground">{lo}–{money(hi)}</span> на кола
              </p>
            )}
          </div>
          <div>
            <h3 className="eyebrow text-muted-foreground">Условия</h3>
            <div className="mt-2.5 flex flex-wrap gap-2">
              {TRIP_OPTIONS.map((o) => {
                const on = options.includes(o)
                return (
                  <button
                    key={o}
                    type="button"
                    aria-pressed={on}
                    onClick={() => toggleOption(o)}
                    className={cn(
                      "inline-flex h-10 items-center gap-1.5 rounded-md border px-3 text-[0.875rem] font-semibold transition-colors",
                      on ? "border-foreground bg-foreground text-background" : "text-muted-foreground hover:border-foreground/40 hover:text-foreground",
                    )}
                  >
                    <motion.span aria-hidden="true" animate={{ rotate: on ? 45 : 0 }} className="inline-block text-base leading-none">
                      +
                    </motion.span>
                    {o}
                  </button>
                )
              })}
            </div>
          </div>
        </section>

        {/* 5 · what dealers will see */}
        <section className="px-5 py-6 sm:px-7">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <h3 className="eyebrow text-muted-foreground">Така ще те видят автокъщите</h3>
            <p className="text-[0.875rem]">
              <span className="figure text-[1.125rem] font-bold text-primary">
                <NumberFlow value={waiting.length} />
              </span>{" "}
              <span className="text-muted-foreground">
                {requestsWord(waiting.length)} {waiting.length === 1 ? "чака" : "чакат"} по маршрута{waitingCars > waiting.length ? ` (${carsLabel(waitingCars)})` : ""}
              </span>
            </p>
          </div>
          <div className="mt-3 rounded-lg border bg-card p-4 shadow-[0_1px_2px_hsl(var(--foreground)/0.05)] sm:p-5">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="min-w-0">
                <p className="flex flex-wrap items-center gap-x-2 font-semibold">
                  {state.company} <Verified />
                </p>
                <p className="mt-1 text-[1.0625rem] font-semibold">
                  {stops.map((s) => cityName(s)).join(" → ")}
                </p>
                <p className="mt-1 text-[0.875rem] text-muted-foreground">
                  Тръгва {fmtDayWd(depart)} · {spotsLabel(free)}
                  {options.length ? ` · ${options.join(" · ").toLowerCase()}` : ""}
                </p>
              </div>
              <div className="text-right">
                <p className="figure text-[1.5rem] font-bold leading-none">{negotiable || !Number(price) ? "по договаряне" : money(Number(price))}</p>
                {!negotiable && Number(price) > 0 && <p className="mt-1 text-[0.8125rem] text-muted-foreground">на кола</p>}
              </div>
            </div>
            <div className="mt-4 flex items-center justify-between gap-3 border-t pt-4">
              <MiniDeck free={free} capacity={capacity} />
              <span className="inline-flex h-9 items-center rounded-md bg-primary px-3 text-[0.875rem] font-semibold text-primary-foreground">Покажи контакт</span>
            </div>
          </div>
        </section>
      </div>

      <div className="flex shrink-0 items-center justify-between gap-3 border-t bg-card px-5 py-4 pb-[max(1rem,env(safe-area-inset-bottom))] sm:px-7">
        <p className="hidden text-[0.875rem] text-muted-foreground sm:block">
          {cityName(stops[0])} → {cityName(stops[stops.length - 1])} · {fmtDayWd(depart)}
        </p>
        <Button size="lg" onClick={publish} disabled={!valid || phase === "publishing"} className="w-full overflow-hidden sm:w-auto">
          {phase === "publishing" && <span aria-hidden="true" className="shimmer absolute inset-0" />}
          {phase === "publishing" ? "Публикуване…" : `Публикувай ${spotsLabel(free)}`}
        </Button>
      </div>
    </>
  )
}

function CitySelect({ id, value, onChange, hint }: { id: string; value: CityId; onChange: (c: CityId) => void; hint: string }) {
  return (
    <div className="relative">
      <span className="pointer-events-none absolute left-3.5 top-2 text-[0.6875rem] font-semibold text-muted-foreground">{hint}</span>
      <select
        id={id}
        value={value}
        onChange={(e) => onChange(e.target.value as CityId)}
        className="h-14 w-full cursor-pointer appearance-none rounded-md border bg-card pb-1.5 pl-3.5 pr-10 pt-5 text-[1rem] font-semibold outline-none transition-colors hover:border-foreground/35 focus:border-primary"
      >
        {COUNTRIES.map(([code, name]) => {
          const list = CITY_IDS.filter((c) => CITIES[c].cc === code)
          if (!list.length) return null
          return (
            <optgroup key={code} label={name}>
              {list.map((c) => (
                <option key={c} value={c}>
                  {CITIES[c].name} · {code}
                </option>
              ))}
            </optgroup>
          )
        })}
      </select>
      <span aria-hidden="true" className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-muted-foreground">
        ▾
      </span>
    </div>
  )
}
