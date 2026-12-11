import { useMemo } from "react"
import { fitsTrip, matchTrip, REVEALS_PREV_WEEK, type Req, type Trip } from "./data"
import { useStore } from "./store"

export interface Derived {
  upcoming: Trip[]
  transit: Trip[]
  done: Trip[]
  /** trips drawn on the map: upcoming + in transit */
  mapTrips: Trip[]
  requests: Req[]
  tripOf: Map<string, string>
  matched: Req[]
  matchedValue: number
  new24h: number
  freeSpots: number
  capacity: number
  fillRate: number
  reveals7d: number
  revealsDelta: number
  demandFor: Map<string, number>
  hottest: { trip: Trip; cars: number } | null
}

export function useDerived(): Derived {
  const { state } = useStore()
  const { trips, requests, reveals7d } = state
  return useMemo(() => {
    const upcoming = trips.filter((t) => t.status === "upcoming").sort((a, b) => a.depart - b.depart)
    const transit = trips.filter((t) => t.status === "transit")
    const done = trips.filter((t) => t.status === "done").sort((a, b) => b.depart - a.depart)
    const sorted = [...requests].sort((a, b) => b.postedAt - a.postedAt)
    const tripOf = new Map<string, string>()
    const demandFor = new Map<string, number>()
    const matched: Req[] = []
    for (const r of sorted) {
      if (r.status === "offered") {
        if (r.offer?.tripId) tripOf.set(r.id, r.offer.tripId)
        continue
      }
      const t = matchTrip(r, upcoming)
      if (t) {
        tripOf.set(r.id, t.id)
        matched.push(r)
      }
      // demand per trip: every open request it could carry, not only the ones it is best for
      for (const u of upcoming) if (fitsTrip(r, u)) demandFor.set(u.id, (demandFor.get(u.id) ?? 0) + r.qty)
    }
    const matchedValue = matched.reduce((s, r) => s + (r.budget ?? 0) * r.qty, 0)
    const dayAgo = Date.now() - 86_400_000
    const new24h = matched.filter((r) => r.postedAt > dayAgo).length
    const live = upcoming.filter((t) => t.visible)
    const freeSpots = live.reduce((s, t) => s + t.free, 0)
    const capacity = upcoming.reduce((s, t) => s + t.capacity, 0)
    const taken = upcoming.reduce((s, t) => s + (t.capacity - t.free), 0)
    const fillRate = capacity ? taken / capacity : 0
    const week = reveals7d.reduce((s, n) => s + n, 0)
    let hottest: Derived["hottest"] = null
    for (const t of upcoming) {
      const cars = demandFor.get(t.id) ?? 0
      if (!cars) continue
      if (!hottest || cars / Math.max(1, t.free) > hottest.cars / Math.max(1, hottest.trip.free)) hottest = { trip: t, cars }
    }
    return {
      upcoming,
      transit,
      done,
      mapTrips: [...upcoming.filter((t) => t.visible), ...transit],
      requests: sorted,
      tripOf,
      matched,
      matchedValue,
      new24h,
      freeSpots,
      capacity,
      fillRate,
      reveals7d: week,
      revealsDelta: week - REVEALS_PREV_WEEK,
      demandFor,
      hottest,
    }
  }, [trips, requests, reveals7d])
}
