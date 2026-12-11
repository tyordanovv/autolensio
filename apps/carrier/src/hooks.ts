import { useEffect, useState, useSyncExternalStore, type PointerEvent } from "react"

/** Current time, refreshed every `ms` (relative times, countdowns). */
export function useNow(ms = 30_000) {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), ms)
    return () => window.clearInterval(id)
  }, [ms])
  return now
}

export function useMedia(query: string) {
  return useSyncExternalStore(
    (cb) => {
      const m = window.matchMedia(query)
      m.addEventListener("change", cb)
      return () => m.removeEventListener("change", cb)
    },
    () => window.matchMedia(query).matches,
    () => false,
  )
}

export function useReducedMotionPref() {
  return useMedia("(prefers-reduced-motion: reduce)")
}

export type View = "overview" | "requests" | "trips"
const VIEWS: View[] = ["overview", "requests", "trips"]

function readHash(): View {
  const h = window.location.hash.replace("#", "") as View
  return VIEWS.includes(h) ? h : "overview"
}

/** Views route on a plain #name, which survives the artifact viewer. */
export function useHashView(): [View, (v: View) => void] {
  const [view, setView] = useState<View>(readHash)
  useEffect(() => {
    const on = () => setView(readHash())
    window.addEventListener("hashchange", on)
    return () => window.removeEventListener("hashchange", on)
  }, [])
  const go = (v: View) => {
    if (v === view) return
    try {
      window.location.hash = v
    } catch {
      /* ignore */
    }
    setView(v)
  }
  return [view, go]
}

/** Pointer-following spotlight for ink panels: sets --mx/--my on the element. */
export function spotlight(e: PointerEvent<HTMLElement>) {
  const el = e.currentTarget
  const r = el.getBoundingClientRect()
  el.style.setProperty("--mx", `${e.clientX - r.left}px`)
  el.style.setProperty("--my", `${e.clientY - r.top}px`)
}

/** False for a moment after mount, so figures can roll up from zero on arrival. */
export function useWarm(delay = 300) {
  const [warm, setWarm] = useState(false)
  useEffect(() => {
    const id = window.setTimeout(() => setWarm(true), delay)
    return () => window.clearTimeout(id)
  }, [delay])
  return warm
}
