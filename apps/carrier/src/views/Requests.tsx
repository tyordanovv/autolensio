import { useMemo, useState } from "react"
import { AnimatePresence, motion } from "motion/react"
import { cc, cityName, COUNTRY_NAMES, fitsTrip, routeLabel } from "@/data"
import { fmtDayWd, requestsWord } from "@/lib/format"
import { cn } from "@/lib/cn"
import { useMedia, useNow, spotlight } from "@/hooks"
import { useStore } from "@/store"
import { useDerived } from "@/selectors"
import { PageHeader } from "@/components/Shell"
import { Button, Segmented } from "@/components/ui"
import { RequestRow } from "@/components/RequestRow"
import { RouteMap } from "@/map/RouteMap"

type Scope = "mine" | "offered" | "all" | "dealer" | "private"
type Sort = "new" | "price" | "soon"

export function Requests() {
  const { state, dispatch } = useStore()
  const d = useDerived()
  const now = useNow(30_000)
  const wide = useMedia("(min-width: 1280px)")
  const [scope, setScope] = useState<Scope>("mine")
  const [sort, setSort] = useState<Sort>("new")
  const [q, setQ] = useState("")
  const filterTrip = state.tripFilter ? d.upcoming.find((t) => t.id === state.tripFilter) : undefined

  const open = d.requests
  const counts = useMemo(
    () => ({
      mine: d.matched.length,
      offered: open.filter((r) => r.status === "offered").length,
      all: open.length,
      dealer: open.filter((r) => r.requester.type === "dealer").length,
      private: open.filter((r) => r.requester.type === "private").length,
    }),
    [open, d.matched],
  )

  const list = useMemo(() => {
    const needle = q.trim().toLowerCase()
    let l = open.filter((r) => {
      if (filterTrip) return r.status === "open" ? fitsTrip(r, filterTrip) : r.offer?.tripId === filterTrip.id
      if (scope === "mine") return r.status === "open" && d.tripOf.has(r.id)
      if (scope === "offered") return r.status === "offered"
      if (scope === "dealer") return r.requester.type === "dealer"
      if (scope === "private") return r.requester.type === "private"
      return true
    })
    if (needle) {
      l = l.filter((r) =>
        [r.car.name, r.requester.name, cityName(r.from), cityName(r.to), r.car.body].some((s) => s.toLowerCase().includes(needle)),
      )
    }
    const sorted = [...l]
    if (sort === "price") sorted.sort((a, b) => (b.budget ?? 0) - (a.budget ?? 0))
    else if (sort === "soon") sorted.sort((a, b) => a.pickFrom - b.pickFrom)
    else sorted.sort((a, b) => Number(d.tripOf.has(b.id)) - Number(d.tripOf.has(a.id)) || b.postedAt - a.postedAt)
    return sorted
  }, [open, scope, sort, q, filterTrip, d.tripOf])


  const mapReqs = useMemo(() => (filterTrip ? list : open), [filterTrip, list, open])

  return (
    <div className="grid gap-7">
      <PageHeader
        eyebrow="Борса за автовози"
        title="Заявки за превоз"
        sub={
          <>
            От автокъщи и частни лица. {counts.mine} {requestsWord(counts.mine)} минават по курсовете ти: отговори с оферта и запази място.
          </>
        }
        actions={
          <Button size="lg" variant="outline" onClick={() => dispatch({ type: "composer", open: true })}>
            <span aria-hidden="true" className="text-xl leading-none text-primary">
              +
            </span>
            Публикувай свободни места
          </Button>
        }
      />

      <div className="flex flex-wrap items-center justify-between gap-3">
        {filterTrip ? (
          <motion.div initial={{ opacity: 0, scale: 0.96 }} animate={{ opacity: 1, scale: 1 }} className="flex flex-wrap items-center gap-2">
            <span className="eyebrow text-muted-foreground">Курс</span>
            <span className="inline-flex h-11 items-center gap-2 rounded-md border border-primary bg-primary/[0.06] pl-3 pr-1 text-[0.9375rem] font-semibold">
              {routeLabel(filterTrip.stops)} · {fmtDayWd(filterTrip.depart)}
              <button
                type="button"
                onClick={() => dispatch({ type: "tripFilter", id: null })}
                className="grid h-9 w-9 place-items-center rounded text-lg text-muted-foreground transition-colors hover:bg-primary/10 hover:text-foreground"
                aria-label="Махни филтъра по курс"
              >
                ×
              </button>
            </span>
          </motion.div>
        ) : (
          <Segmented
            id="req-scope"
            value={scope}
            onChange={setScope}
            options={[
              { id: "mine", label: "По курсовете ми", count: counts.mine },
              ...(counts.offered ? [{ id: "offered" as Scope, label: "С оферта", count: counts.offered }] : []),
              { id: "all", label: "Всички", count: counts.all },
              { id: "dealer", label: "Автокъщи", count: counts.dealer },
              { id: "private", label: "Частни лица", count: counts.private },
            ]}
          />
        )}
        <div className="flex w-full flex-wrap items-center gap-2 sm:w-auto">
          <label htmlFor="req-search" className="sr-only">
            Търсене
          </label>
          <input
            id="req-search"
            type="search"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Град, марка, автокъща"
            className="h-11 min-w-0 flex-1 rounded-md border bg-card px-3.5 outline-none transition-colors placeholder:text-muted-foreground/70 focus:border-primary sm:w-60 sm:flex-none"
          />
          <label htmlFor="req-sort" className="sr-only">
            Подреди по
          </label>
          <select
            id="req-sort"
            value={sort}
            onChange={(e) => setSort(e.target.value as Sort)}
            className="h-11 cursor-pointer rounded-md border bg-card px-3 font-semibold outline-none focus:border-primary"
          >
            <option value="new">Най-нови</option>
            <option value="price">Най-висока цена</option>
            <option value="soon">Най-скоро вземане</option>
          </select>
        </div>
      </div>

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_minmax(0,25rem)] 2xl:grid-cols-[minmax(0,1fr)_minmax(0,30rem)]">
        <section className="@container min-w-0 overflow-hidden rounded-lg border bg-card" aria-label="Списък със заявки">
          <div className="hidden grid-cols-[minmax(0,1fr)_minmax(0,1.25fr)_auto] gap-x-6 border-b bg-muted/50 px-5 py-2.5 @[38rem]:grid @[60rem]:grid-cols-[minmax(0,0.95fr)_minmax(0,1.05fr)_minmax(0,1.35fr)_auto]">
            <span className="eyebrow text-muted-foreground">Заявител и кола</span>
            <span className="eyebrow text-muted-foreground">Маршрут</span>
            <span className="eyebrow hidden text-muted-foreground @[60rem]:block">Бележка</span>
            <span className="eyebrow text-right text-muted-foreground">Цена</span>
          </div>
          <ul>
            <AnimatePresence initial={false} mode="popLayout">
              {list.map((r) => (
                <RequestRow key={r.id} req={r} trip={d.upcoming.find((t) => t.id === d.tripOf.get(r.id))} now={now} />
              ))}
            </AnimatePresence>
          </ul>
          {list.length === 0 && (
            <div className="px-6 py-14 text-center">
              <p className="display text-[1.375rem] font-bold">Няма заявки с тези филтри</p>
              <p className="mt-2 text-muted-foreground">Пробвай „Всички“ или друг град.</p>
              <Button
                variant="outline"
                className="mt-5"
                onClick={() => {
                  setQ("")
                  setScope("all")
                  dispatch({ type: "tripFilter", id: null })
                }}
              >
                Покажи всички
              </Button>
            </div>
          )}
        </section>

        {wide && (
          <aside
            onPointerMove={spotlight}
            className="sticky top-6 isolate overflow-hidden rounded-lg bg-ink text-ink-foreground"
            aria-label="Карта на заявките"
          >
            <div aria-hidden="true" className="grid-fine absolute inset-0 -z-10" />
            <div aria-hidden="true" className="grid-spotlight absolute inset-0 -z-10" />
            <div className="px-5 pt-4">
              <p className="display text-[1.25rem] font-bold text-white">{filterTrip ? routeLabel(filterTrip.stops) : "Откъде тръгват"}</p>
              <p className="mt-1 text-[0.8125rem] text-white/55">Посочи ред или пин, за да видиш маршрута</p>
            </div>
            <RouteMap
              trips={filterTrip ? [filterTrip] : d.mapTrips}
              requests={mapReqs}
              tripOf={d.tripOf}
              hoverReq={state.hoverReq}
              selectedReq={state.selectedReq}
              hoverTrip={filterTrip?.id ?? null}
              layers={{ trips: true, requests: true }}
              onHoverReq={(id) => dispatch({ type: "hover", req: id })}
              onSelectReq={(id) => dispatch({ type: "select", id })}
              className={cn("h-[min(24rem,calc(100vh-20rem))] min-h-[17rem] w-full")}
            />
            <Directions />
          </aside>
        )}
      </div>
    </div>
  )
}

/** Where the open requests run, country to country: the board's demand at a glance. */
function Directions() {
  const d = useDerived()
  const rows = useMemo(() => {
    const m = new Map<string, { from: string; to: string; n: number; mine: number }>()
    for (const r of d.requests) {
      if (r.status !== "open") continue
      const k = `${cc(r.from)}-${cc(r.to)}`
      const row = m.get(k) ?? { from: cc(r.from), to: cc(r.to), n: 0, mine: 0 }
      row.n += r.qty
      if (d.tripOf.has(r.id)) row.mine += r.qty
      m.set(k, row)
    }
    return [...m.values()].sort((a, b) => b.n - a.n).slice(0, 5)
  }, [d.requests, d.tripOf])
  const max = Math.max(1, ...rows.map((r) => r.n))
  return (
    <div className="border-t border-white/10 px-5 pb-5 pt-4">
      <div className="flex flex-wrap items-baseline justify-between gap-x-3 gap-y-1">
        <p className="eyebrow text-white/50">Направления, брой коли</p>
        <p className="flex items-center gap-3 text-[0.75rem] text-white/50">
          <span className="flex items-center gap-1.5">
            <span className="h-1.5 w-3 rounded-full bg-signal" /> по курсовете ти
          </span>
          <span className="flex items-center gap-1.5">
            <span className="h-1.5 w-3 rounded-full bg-white/35" /> други
          </span>
        </p>
      </div>
      <ul className="mt-3 grid gap-2.5">
        {rows.map((r) => (
          <li key={r.from + r.to} className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-3 gap-y-1">
            <span className="truncate text-[0.875rem] text-white/85">
              {COUNTRY_NAMES[r.from] ?? r.from} → {COUNTRY_NAMES[r.to] ?? r.to}
            </span>
            <span className="figure text-[0.9375rem] font-bold text-white">{r.n}</span>
            <span className="relative col-span-2 h-1.5 overflow-hidden rounded-full bg-white/10">
              <motion.span
                className="absolute inset-y-0 left-0 rounded-full bg-white/35"
                initial={{ width: 0 }}
                animate={{ width: `${(r.n / max) * 100}%` }}
                transition={{ duration: 0.9, ease: [0.22, 1, 0.36, 1] }}
              />
              <motion.span
                className="absolute inset-y-0 left-0 rounded-full bg-signal"
                initial={{ width: 0 }}
                animate={{ width: `${(r.mine / max) * 100}%` }}
                transition={{ duration: 0.9, delay: 0.15, ease: [0.22, 1, 0.36, 1] }}
              />
            </span>
          </li>
        ))}
      </ul>
    </div>
  )
}
