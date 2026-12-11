import { createContext, useContext, useEffect, useReducer, type Dispatch, type ReactNode } from "react"
import {
  initialRequests,
  initialTrips,
  LIVE_REQUESTS,
  LIVE_REVEALS,
  matchTrip,
  REVEALS_7D,
  routeLabel,
  cityName,
  type Req,
  type Trip,
} from "./data"
import { money } from "./lib/format"

export interface Toast {
  id: number
  title: string
  body?: string
  tone?: "info" | "success"
  action?: { label: string; act: Action }
}

export interface State {
  trips: Trip[]
  requests: Req[]
  reveals7d: number[]
  toasts: Toast[]
  company: string
  /** UI state shared across views */
  selectedReq: string | null
  composerOpen: boolean
  tripFilter: string | null
  hoverReq: string | null
  hoverTrip: string | null
}

export type Action =
  | { type: "setFree"; id: string; free: number }
  | { type: "addTrips"; trips: Trip[] }
  | { type: "removeTrip"; id: string }
  | { type: "toggleVisible"; id: string }
  | { type: "sendOffer"; reqId: string; price: number; tripId: string | null }
  | { type: "arrive"; req: Req }
  | { type: "reveal"; tripId: string }
  | { type: "toast"; toast: Omit<Toast, "id"> }
  | { type: "dismiss"; id: number }
  | { type: "company"; name: string }
  | { type: "unfresh"; id: string }
  | { type: "select"; id: string | null }
  | { type: "composer"; open: boolean }
  | { type: "tripFilter"; id: string | null }
  | { type: "hover"; req?: string | null; trip?: string | null }

const COMPANY_KEY = "autolensio-carrier-demo-company"
export const DEFAULT_COMPANY = "Автовоз Експрес ЕООД"

let toastSeq = 1

function loadCompany() {
  try {
    return localStorage.getItem(COMPANY_KEY) || DEFAULT_COMPANY
  } catch {
    return DEFAULT_COMPANY
  }
}

function init(): State {
  return {
    trips: initialTrips(),
    requests: initialRequests(),
    reveals7d: [...REVEALS_7D],
    toasts: [],
    company: loadCompany(),
    selectedReq: null,
    composerOpen: false,
    tripFilter: null,
    hoverReq: null,
    hoverTrip: null,
  }
}

function reducer(s: State, a: Action): State {
  switch (a.type) {
    case "setFree":
      return { ...s, trips: s.trips.map((t) => (t.id === a.id ? { ...t, free: Math.max(0, Math.min(t.capacity, a.free)) } : t)) }
    case "addTrips":
      return { ...s, trips: [...a.trips, ...s.trips] }
    case "removeTrip":
      return { ...s, trips: s.trips.filter((t) => t.id !== a.id), tripFilter: s.tripFilter === a.id ? null : s.tripFilter }
    case "toggleVisible":
      return { ...s, trips: s.trips.map((t) => (t.id === a.id ? { ...t, visible: !t.visible } : t)) }
    case "sendOffer": {
      const r = s.requests.find((x) => x.id === a.reqId)
      if (!r) return s
      return {
        ...s,
        requests: s.requests.map((x) =>
          x.id === a.reqId ? { ...x, status: "offered", offer: { price: a.price, tripId: a.tripId, at: Date.now() } } : x,
        ),
        trips: a.tripId
          ? s.trips.map((t) => (t.id === a.tripId ? { ...t, free: Math.max(0, t.free - r.qty), offers: t.offers + 1 } : t))
          : s.trips,
      }
    }
    case "arrive":
      if (s.requests.some((x) => x.id === a.req.id)) return s
      return { ...s, requests: [a.req, ...s.requests] }
    case "reveal": {
      const series = [...s.reveals7d]
      series[series.length - 1] += 1
      return { ...s, reveals7d: series, trips: s.trips.map((t) => (t.id === a.tripId ? { ...t, reveals: t.reveals + 1 } : t)) }
    }
    case "toast":
      return { ...s, toasts: [...s.toasts.slice(-2), { ...a.toast, id: toastSeq++ }] }
    case "dismiss":
      return { ...s, toasts: s.toasts.filter((t) => t.id !== a.id) }
    case "company": {
      const name = a.name.trim() || DEFAULT_COMPANY
      try {
        localStorage.setItem(COMPANY_KEY, name)
      } catch {
        /* storage may be unavailable in the viewer: keep it for this session */
      }
      return { ...s, company: name }
    }
    case "unfresh":
      return {
        ...s,
        requests: s.requests.map((x) => (x.id === a.id && x.fresh ? { ...x, fresh: false } : x)),
        trips: s.trips.map((t) => (t.id === a.id && t.fresh ? { ...t, fresh: false } : t)),
      }
    case "select":
      return { ...s, selectedReq: a.id, composerOpen: a.id ? false : s.composerOpen }
    case "composer":
      return { ...s, composerOpen: a.open, selectedReq: a.open ? null : s.selectedReq }
    case "tripFilter":
      return { ...s, tripFilter: a.id }
    case "hover":
      return {
        ...s,
        hoverReq: a.req !== undefined ? a.req : s.hoverReq,
        hoverTrip: a.trip !== undefined ? a.trip : s.hoverTrip,
      }
  }
}

const Ctx = createContext<{ state: State; dispatch: Dispatch<Action> } | null>(null)

export function StoreProvider({ children }: { children: ReactNode }) {
  const [state, dispatch] = useReducer(reducer, undefined, init)

  // The board is live: a couple of requests and contact reveals arrive while the demo is open
  useEffect(() => {
    const timers: number[] = []
    for (const live of LIVE_REQUESTS) {
      timers.push(
        window.setTimeout(() => {
          const r: Req = { ...live.req, status: "open", postedAt: Date.now(), fresh: true }
          dispatch({ type: "arrive", req: r })
          const onRoute = matchTrip(r, initialTrips())
          dispatch({
            type: "toast",
            toast: {
              title: onRoute ? "Нова заявка по твоя маршрут" : "Нова заявка",
              body: `${r.car.name} · ${cityName(r.from)} → ${cityName(r.to)}${r.budget ? ` · ${money(r.budget)}` : ""}`,
              action: { label: "Виж заявката", act: { type: "select", id: r.id } },
            },
          })
          window.setTimeout(() => dispatch({ type: "unfresh", id: r.id }), 9000)
        }, live.delay),
      )
    }
    for (const rv of LIVE_REVEALS) {
      timers.push(
        window.setTimeout(() => {
          dispatch({ type: "reveal", tripId: rv.tripId })
          const t = initialTrips().find((x) => x.id === rv.tripId)
          dispatch({
            type: "toast",
            toast: {
              title: `${rv.dealer} видя контакта ти`,
              body: t ? `За курса ${routeLabel(t.stops)}` : undefined,
            },
          })
        }, rv.delay),
      )
    }
    return () => timers.forEach((t) => window.clearTimeout(t))
  }, [])

  return <Ctx.Provider value={{ state, dispatch }}>{children}</Ctx.Provider>
}

export function useStore() {
  const v = useContext(Ctx)
  if (!v) throw new Error("useStore outside StoreProvider")
  return v
}

export function nextTripId(trips: Trip[]) {
  const max = trips.reduce((m, t) => Math.max(m, Number(t.id.slice(2)) || 0), 100)
  return `T-${max + 1}`
}
