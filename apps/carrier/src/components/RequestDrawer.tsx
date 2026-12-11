import { useEffect, useMemo, useState } from "react"
import { AnimatePresence, motion } from "motion/react"
import { cityName, routeLabel, routeMatches, type Req, type Trip } from "@/data"
import { ago, carsLabel, fmtDay, fmtDayWd, fmtRange, money, spotsLabel } from "@/lib/format"
import { cn } from "@/lib/cn"
import { useNow } from "@/hooks"
import { useStore } from "@/store"
import { useDerived } from "@/selectors"
import { Sheet, SheetHeader } from "./Sheet"
import { Button, RequesterTag, Verified } from "./ui"
import { MiniRouteMap } from "./MiniRouteMap"
import { MiniDeck } from "./Deck"

export function RequestDrawer() {
  const { state, dispatch } = useStore()
  const req = state.requests.find((r) => r.id === state.selectedReq) ?? null
  // keep the last request on screen while the sheet animates out
  const [shown, setShown] = useState<Req | null>(req)
  useEffect(() => {
    if (req) setShown(req)
  }, [req])

  return (
    <Sheet open={!!req} onClose={() => dispatch({ type: "select", id: null })} label="Заявка за превоз">
      {shown && <DrawerBody key={shown.id} req={req ?? shown} />}
    </Sheet>
  )
}

function DrawerBody({ req }: { req: Req }) {
  const { dispatch } = useStore()
  const { upcoming, tripOf } = useDerived()
  const now = useNow(30_000)
  const close = () => dispatch({ type: "select", id: null })

  const candidates = useMemo(
    () => upcoming.filter((t) => routeMatches(t.stops, req.from, req.to)).sort((a, b) => a.depart - b.depart),
    [upcoming, req.from, req.to],
  )
  const best = upcoming.find((t) => t.id === tripOf.get(req.id))
  const [tripId, setTripId] = useState<string | null>(best?.id ?? candidates.find((t) => t.free >= req.qty)?.id ?? null)
  const trip = upcoming.find((t) => t.id === tripId) ?? null
  const [price, setPrice] = useState<string>(String(req.offer?.price ?? req.budget ?? suggestedPrice(req)))
  const [msg, setMsg] = useState(() => defaultMessage(req, trip))
  const [phase, setPhase] = useState<"form" | "sending" | "sent">(req.status === "offered" ? "sent" : "form")

  useEffect(() => {
    if (phase === "form") setMsg(defaultMessage(req, trip))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tripId])

  const priceN = Number(price.replace(/[^\d]/g, ""))
  const valid = priceN > 0 && (!trip || trip.free >= req.qty)

  const send = () => {
    if (!valid) return
    setPhase("sending")
    window.setTimeout(() => {
      dispatch({ type: "sendOffer", reqId: req.id, price: priceN, tripId })
      setPhase("sent")
      dispatch({
        type: "toast",
        toast: {
          title: "Офертата е изпратена",
          body: trip
            ? `${req.requester.name} · ${req.qty === 1 ? "1 място е запазено" : `${req.qty} места са запазени`} в курса ${routeLabel(trip.stops)}`
            : `${req.requester.name} ще получи офертата ти`,
          tone: "success",
        },
      })
    }, 850)
  }

  return (
    <>
      <SheetHeader
        onClose={close}
        eyebrow={
          <span>
            Заявка № {req.id.slice(2)} · {ago(req.postedAt, now)}
          </span>
        }
        title={
          <>
            {req.car.name}
            <span className="text-muted-foreground"> {req.car.year}</span>
          </>
        }
      >
        <div className="mt-3 flex flex-wrap items-center gap-x-2.5 gap-y-1.5">
          <RequesterTag type={req.requester.type} />
          <span className="font-semibold">{req.requester.name}</span>
          {req.requester.verified && <Verified />}
          <span className="text-[0.875rem] text-muted-foreground">· {req.requester.city}</span>
        </div>
      </SheetHeader>

      <div className="thin-scroll flex-1 overflow-y-auto">
        {/* route on ink */}
        <div className="relative bg-ink px-5 pb-5 pt-4 text-ink-foreground sm:px-7">
          <div aria-hidden="true" className="grid-fine absolute inset-0" />
          <MiniRouteMap stops={[req.from, req.to]} className="relative mx-auto max-h-[13rem]" dashed />
          <div className="relative mt-3 grid grid-cols-2 gap-4 border-t border-white/10 pt-4">
            <div>
              <p className="eyebrow text-white/50">Вземане</p>
              <p className="mt-1.5 font-semibold">{cityName(req.from)}</p>
              <p className="text-[0.875rem] text-white/60">{fmtRange(req.pickFrom, req.pickTo)}</p>
            </div>
            <div className="text-right">
              <p className="eyebrow text-white/50">Доставка</p>
              <p className="mt-1.5 font-semibold">{cityName(req.to)}</p>
              <p className="text-[0.875rem] text-white/60">{req.requester.type === "dealer" ? "до автокъщата" : "до адрес"}</p>
            </div>
          </div>
        </div>

        {/* facts */}
        <dl className="grid grid-cols-2 border-b sm:grid-cols-4">
          {[
            ["Каросерия", req.car.body],
            ["Брой", carsLabel(req.qty)],
            ["Движение", req.car.runs ? "в движение" : "не е в движение"],
            ["Предлага", req.budget ? `${money(req.budget)}${req.qty > 1 ? " / кола" : ""}` : "чака оферти"],
          ].map(([k, v], i) => (
            <div key={k} className={cn("border-border px-5 py-4", i % 2 === 1 && "border-l", i > 1 && "border-t sm:border-t-0", i === 2 && "sm:border-l")}>
              <dt className="eyebrow text-muted-foreground">{k}</dt>
              <dd className={cn("mt-1.5 font-semibold", !req.car.runs && k === "Движение" && "text-primary")}>{v}</dd>
            </div>
          ))}
        </dl>

        <div className="px-5 py-6 sm:px-7">
          <p className="eyebrow text-muted-foreground">Бележка от {req.requester.type === "dealer" ? "автокъщата" : "клиента"}</p>
          <p className="mt-2 rounded-md bg-muted px-4 py-3 text-[0.9375rem] leading-relaxed">{req.note}</p>
        </div>

        <AnimatePresence mode="wait" initial={false}>
          {phase === "sent" ? (
            <motion.div
              key="sent"
              initial={{ opacity: 0, y: 12 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
              className="px-5 pb-8 sm:px-7"
            >
              <SentState req={req} trips={upcoming} />
            </motion.div>
          ) : (
            <motion.div key="form" exit={{ opacity: 0, y: -8, transition: { duration: 0.2 } }} className="border-t px-5 pb-8 pt-6 sm:px-7">
              <h3 className="display text-[1.375rem] font-bold">Твоята оферта</h3>

              {/* which trip */}
              <p className="eyebrow mt-5 text-muted-foreground">В кой курс</p>
              <div className="mt-2.5 grid gap-2" role="radiogroup" aria-label="Курс">
                {candidates.map((t) => (
                  <TripChoice key={t.id} trip={t} need={req.qty} selected={tripId === t.id} best={best?.id === t.id} onSelect={() => setTripId(t.id)} req={req} />
                ))}
                <button
                  type="button"
                  role="radio"
                  aria-checked={tripId === null}
                  onClick={() => setTripId(null)}
                  className={cn(
                    "flex items-center justify-between gap-3 rounded-md border px-4 py-3 text-left transition-colors",
                    tripId === null ? "border-primary bg-primary/[0.06]" : "hover:border-foreground/30",
                  )}
                >
                  <span>
                    <span className="block font-semibold">Отделен курс</span>
                    <span className="text-[0.875rem] text-muted-foreground">
                      {candidates.length ? "Ще уговорите дата директно" : "Никой от курсовете ти не минава оттук"}
                    </span>
                  </span>
                  <Radio on={tripId === null} />
                </button>
              </div>

              {/* price */}
              <label htmlFor="offer-price" className="eyebrow mt-6 block text-muted-foreground">
                Цена на кола
              </label>
              <div className="mt-2.5 flex flex-wrap items-center gap-2">
                <div className="relative">
                  <input
                    id="offer-price"
                    inputMode="numeric"
                    value={price}
                    onChange={(e) => setPrice(e.target.value.replace(/[^\d]/g, "").slice(0, 5))}
                    className="figure h-12 w-36 rounded-md border bg-card pl-4 pr-9 text-[1.375rem] font-bold outline-none transition-colors focus:border-primary"
                  />
                  <span className="figure pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[1.125rem] font-bold text-muted-foreground">€</span>
                </div>
                {req.budget && priceN !== req.budget && (
                  <button
                    type="button"
                    onClick={() => setPrice(String(req.budget))}
                    className="h-10 rounded-md border border-dashed px-3 text-[0.875rem] font-semibold text-muted-foreground transition-colors hover:border-primary hover:text-primary"
                  >
                    Приеми {money(req.budget)}
                  </button>
                )}
                {req.qty > 1 && priceN > 0 && (
                  <span className="text-[0.875rem] text-muted-foreground">
                    общо <span className="figure font-bold text-foreground">{money(priceN * req.qty)}</span>
                  </span>
                )}
              </div>

              <label htmlFor="offer-msg" className="eyebrow mt-6 block text-muted-foreground">
                Съобщение
              </label>
              <textarea
                id="offer-msg"
                rows={3}
                value={msg}
                onChange={(e) => setMsg(e.target.value)}
                className="mt-2.5 w-full resize-none rounded-md border bg-card px-4 py-3 text-[0.9375rem] leading-relaxed outline-none transition-colors focus:border-primary"
              />
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {phase !== "sent" && (
        <div className="flex shrink-0 items-center justify-between gap-3 border-t bg-card px-5 py-4 pb-[max(1rem,env(safe-area-inset-bottom))] sm:px-7">
          <p className="hidden text-[0.875rem] text-muted-foreground sm:block">
            {trip ? (
              <>
                Запазва {carsLabel(req.qty)} в курса на <span className="font-semibold text-foreground">{fmtDay(trip.depart)}</span>
              </>
            ) : (
              "Контактът ти се показва след приета оферта"
            )}
          </p>
          <Button size="lg" onClick={send} disabled={!valid || phase === "sending"} className="w-full overflow-hidden sm:w-auto">
            {phase === "sending" && <span aria-hidden="true" className="shimmer absolute inset-0" />}
            {phase === "sending" ? "Изпращане…" : `Изпрати оферта · ${priceN ? money(priceN) : "—"}`}
          </Button>
        </div>
      )}
    </>
  )
}

function TripChoice({ trip, need, selected, best, onSelect, req }: { trip: Trip; need: number; selected: boolean; best: boolean; onSelect: () => void; req: Req }) {
  const full = trip.free < need
  const inWindow = trip.depart >= req.pickFrom - 1 && trip.depart <= req.pickTo
  return (
    <button
      type="button"
      role="radio"
      aria-checked={selected}
      disabled={full}
      onClick={onSelect}
      className={cn(
        "flex items-center justify-between gap-3 rounded-md border px-4 py-3 text-left transition-colors disabled:opacity-50",
        selected ? "border-primary bg-primary/[0.06]" : "hover:border-foreground/30",
      )}
    >
      <span className="min-w-0">
        <span className="flex flex-wrap items-center gap-x-2">
          <span className="font-semibold">{routeLabel(trip.stops)}</span>
          {best && <span className="tag border-primary text-primary">най-добро съвпадение</span>}
        </span>
        <span className="mt-1 flex flex-wrap items-center gap-x-2 text-[0.875rem] text-muted-foreground">
          <span className={cn(!inWindow && "text-foreground")}>{fmtDayWd(trip.depart)}</span>
          {!inWindow && <span>· извън датите на заявката</span>}
          <span>· {full ? "няма място" : spotsLabel(trip.free)}</span>
        </span>
      </span>
      <span className="flex shrink-0 items-center gap-3">
        <MiniDeck free={trip.free} capacity={trip.capacity} className="hidden sm:inline-grid" />
        <Radio on={selected} />
      </span>
    </button>
  )
}

function Radio({ on }: { on: boolean }) {
  return (
    <span className={cn("grid h-5 w-5 shrink-0 place-items-center rounded-full border-2 transition-colors", on ? "border-primary" : "border-foreground/25")}>
      <motion.span className="h-2.5 w-2.5 rounded-full bg-primary" initial={false} animate={{ scale: on ? 1 : 0 }} transition={{ type: "spring", stiffness: 600, damping: 30 }} />
    </span>
  )
}

function SentState({ req, trips }: { req: Req; trips: Trip[] }) {
  const { dispatch } = useStore()
  const trip = trips.find((t) => t.id === req.offer?.tripId)
  return (
    <div className="rounded-lg border bg-card px-5 py-6 text-center">
      <svg viewBox="0 0 52 52" className="mx-auto h-14 w-14" aria-hidden="true">
        <motion.circle cx="26" cy="26" r="24" fill="none" stroke="hsl(var(--primary))" strokeWidth="2.5" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.6, ease: [0.22, 1, 0.36, 1] }} />
        <motion.path d="M15 27 L23 34.5 L38 18.5" fill="none" stroke="hsl(var(--primary))" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" initial={{ pathLength: 0 }} animate={{ pathLength: 1 }} transition={{ duration: 0.45, delay: 0.45, ease: [0.22, 1, 0.36, 1] }} />
      </svg>
      <p className="display mt-4 text-[1.5rem] font-bold">Офертата е изпратена</p>
      <p className="mx-auto mt-2 max-w-[26rem] text-[0.9375rem] leading-relaxed text-muted-foreground">
        {req.offer && (
          <>
            <span className="figure font-bold text-foreground">{money(req.offer.price)}</span>
            {req.qty > 1 ? " на кола" : ""} за {req.requester.name}.{" "}
          </>
        )}
        {trip ? (
          <>
            {carsLabel(req.qty)} {req.qty === 1 ? "е запазена" : "са запазени"} в курса {routeLabel(trip.stops)} на {fmtDayWd(trip.depart)}. Остават {spotsLabel(trip.free)}.
          </>
        ) : (
          "Ще получиш известие, когато отговорят."
        )}
      </p>
      {trip && (
        <div className="mt-5 flex justify-center">
          <MiniDeck free={trip.free} capacity={trip.capacity} />
        </div>
      )}
      <Button variant="outline" className="mt-6" onClick={() => dispatch({ type: "select", id: null })}>
        Обратно към заявките
      </Button>
    </div>
  )
}

function suggestedPrice(req: Req) {
  return req.to === "sofia" || req.to === "plovdiv" ? 620 : 560
}

function defaultMessage(req: Req, trip: Trip | null) {
  const hello = req.requester.type === "dealer" ? "Здравейте" : `Здравейте, ${req.requester.name.split(" ")[0]}`
  if (!trip) return `${hello}, можем да вземем колата от ${cityName(req.from)} в рамките на ${fmtRange(req.pickFrom, req.pickTo)}. Ще уточним датата по телефона.`
  return `${hello}, минаваме през ${cityName(req.from)} с курса на ${fmtDayWd(trip.depart)} и доставяме в ${cityName(req.to)} около ${fmtDay(trip.arrive)}. Колата е застрахована по CMR.`
}
