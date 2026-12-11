import { useEffect, useMemo, useRef, useState } from "react"
import { CITIES, DOTS } from "@/geo-data"
import { cityName, type Req, type Trip } from "@/data"
import { money } from "@/lib/format"
import { cn } from "@/lib/cn"
import { useReducedMotionPref } from "@/hooks"
import { RouteScene } from "./scene"

interface Props {
  trips: Trip[]
  requests: Req[]
  /** request id -> trip id it matches (or was offered on) */
  tripOf: Map<string, string>
  hoverReq: string | null
  selectedReq: string | null
  hoverTrip: string | null
  layers: { trips: boolean; requests: boolean }
  onHoverReq: (id: string | null) => void
  onSelectReq: (id: string) => void
  className?: string
}

export function RouteMap(props: Props) {
  const { trips, requests, tripOf, hoverReq, selectedReq, hoverTrip, layers, className } = props
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const labelsRef = useRef<HTMLDivElement>(null)
  const cardRef = useRef<HTMLDivElement>(null)
  const sceneRef = useRef<RouteScene | null>(null)
  const cb = useRef(props)
  cb.current = props
  const reduced = useReducedMotionPref()
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    if (!canvasRef.current || !labelsRef.current) return
    let scene: RouteScene | null = null
    try {
      scene = new RouteScene(canvasRef.current, labelsRef.current, {
        reduced,
        onHover: (id) => cb.current.onHoverReq(id),
        onSelect: (id) => cb.current.onSelectReq(id),
        onCardMove: (x, y, visible) => {
          const el = cardRef.current
          if (!el) return
          el.dataset.visible = String(visible)
          if (!visible) return
          const card = el.firstElementChild as HTMLElement | null
          const W = el.parentElement?.clientWidth ?? 0
          const cw = card?.offsetWidth ?? 0
          const ch = card?.offsetHeight ?? 0
          const cx = Math.min(Math.max(x, cw / 2 + 8), Math.max(cw / 2 + 8, W - cw / 2 - 8))
          const cy = y - ch - 18 < 8 ? y + ch + 36 : y
          el.style.transform = `translate(${cx.toFixed(1)}px, ${cy.toFixed(1)}px)`
        },
      })
      sceneRef.current = scene
    } catch {
      setFailed(true)
    }
    return () => {
      scene?.dispose()
      sceneRef.current = null
    }
  }, [reduced])

  useEffect(() => {
    sceneRef.current?.setTrips(trips)
  }, [trips, reduced])

  useEffect(() => {
    sceneRef.current?.setRequests(requests, tripOf)
  }, [requests, tripOf, reduced])

  const emph = hoverReq ?? selectedReq
  useEffect(() => {
    sceneRef.current?.setEmphasis(emph, hoverTrip)
  }, [emph, hoverTrip, reduced])

  useEffect(() => {
    sceneRef.current?.setLayers(layers)
  }, [layers, reduced])

  const emphReq = useMemo(() => requests.find((r) => r.id === emph) ?? null, [requests, emph])
  const emphTrip = emphReq ? trips.find((t) => t.id === tripOf.get(emphReq.id)) : undefined

  if (failed) return <MapFallback trips={trips} requests={requests} className={className} />

  return (
    <div className={cn("relative overflow-hidden", className)}>
      <canvas ref={canvasRef} className="absolute inset-0 h-full w-full touch-pan-y" aria-label="Карта на курсовете и заявките" role="img" />
      <div ref={labelsRef} className="pointer-events-none absolute inset-0" aria-hidden="true" />
      {/* the pinned request's card, placed by the scene above its pin */}
      <div
        ref={cardRef}
        data-visible="false"
        className="pointer-events-none absolute left-0 top-0 z-10 opacity-0 transition-opacity duration-200 data-[visible=true]:opacity-100"
        aria-hidden="true"
      >
        {emphReq && (
          <div className="-translate-x-1/2 -translate-y-[calc(100%+18px)] whitespace-nowrap rounded-md border border-white/15 bg-ink/90 px-3 py-2 text-white shadow-[0_12px_30px_-12px_rgba(0,0,0,0.7)] backdrop-blur-md">
            <p className="text-[0.8125rem] font-semibold leading-tight">
              {emphReq.car.name}
              {emphReq.qty > 1 && <span className="text-white/60"> ×{emphReq.qty}</span>}
            </p>
            <p className="mt-1 flex items-center gap-2 text-[0.8125rem] text-white/65">
              <span>
                {cityName(emphReq.from)} → {cityName(emphReq.to)}
              </span>
              <span className="figure font-bold text-white">{emphReq.budget ? money(emphReq.budget) : "оферти"}</span>
            </p>
            {emphTrip && (
              <p className="eyebrow mt-1.5 text-signal">
                {emphReq.status === "offered" ? "Оферта в курса" : "По курса"} {cityName(emphTrip.stops[0])} → {cityName(emphTrip.stops[emphTrip.stops.length - 1])}
              </p>
            )}
          </div>
        )}
      </div>
    </div>
  )
}

/** SVG version for browsers without WebGL: same dots, flat arcs, pins. */
function MapFallback({ trips, requests, className }: { trips: Trip[]; requests: Req[]; className?: string }) {
  const dots = useMemo(() => {
    const out: string[] = []
    const hi: string[] = []
    for (let i = 0; i < DOTS.length; i += 3) (DOTS[i + 2] ? hi : out).push(`M${DOTS[i]} ${DOTS[i + 1]}h0`)
    return { out: out.join(""), hi: hi.join("") }
  }, [])
  const arc = (ax: number, ay: number, bx: number, by: number) => {
    const mx = (ax + bx) / 2
    const my = (ay + by) / 2 - Math.hypot(bx - ax, by - ay) * 0.22
    return `M${ax} ${ay} Q${mx} ${my} ${bx} ${by}`
  }
  return (
    <div className={cn("relative grid place-items-center overflow-hidden", className)}>
      <svg viewBox="70 30 470 300" className="h-full w-full" role="img" aria-label="Карта на курсовете и заявките">
        <path d={dots.out} stroke="#fff" strokeOpacity="0.18" strokeWidth="2.6" strokeLinecap="round" />
        <path d={dots.hi} stroke="#5b8ef6" strokeOpacity="0.85" strokeWidth="3" strokeLinecap="round" />
        {trips.map((t) => (
          <g key={t.id}>
            {t.stops.slice(1).map((c, i) => {
              const a = CITIES[t.stops[i]].xy
              const b = CITIES[c].xy
              return <path key={c + i} d={arc(a[0], a[1], b[0], b[1])} fill="none" stroke="#5b8ef6" strokeWidth="1.6" className="dash-flow" />
            })}
          </g>
        ))}
        {requests.map((r) => {
          const [x, y] = CITIES[r.from].xy
          return <circle key={r.id} cx={x} cy={y} r="3.2" fill="#fff" />
        })}
      </svg>
    </div>
  )
}
