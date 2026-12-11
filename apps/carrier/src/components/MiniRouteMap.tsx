import { motion } from "motion/react"
import { CITIES, DOTS, type CityId } from "@/geo-data"
import { cn } from "@/lib/cn"
import { useReducedMotionPref } from "@/hooks"

// Dot matrix as two path strings, built once (land + the four Balkan markets)
let cached: { land: string; hi: string } | null = null
function dotPaths() {
  if (cached) return cached
  const land: string[] = []
  const hi: string[] = []
  for (let i = 0; i < DOTS.length; i += 3) (DOTS[i + 2] ? hi : land).push(`M${DOTS[i]} ${DOTS[i + 1]}h0`)
  cached = { land: land.join(""), hi: hi.join("") }
  return cached
}

function hop(a: [number, number], b: [number, number], lift = 0.24) {
  const mx = (a[0] + b[0]) / 2
  const my = (a[1] + b[1]) / 2 - Math.hypot(b[0] - a[0], b[1] - a[1]) * lift
  return `M${a[0]} ${a[1]} Q${mx.toFixed(1)} ${my.toFixed(1)} ${b[0]} ${b[1]}`
}

/** Flat schematic of one route (2+ stops), framed to the route, ink ground. */
export function MiniRouteMap({ stops, className, dashed = false }: { stops: CityId[]; className?: string; dashed?: boolean }) {
  const pts = stops.map((s) => CITIES[s].xy)
  const xs = pts.map((p) => p[0])
  const ys = pts.map((p) => p[1])
  let x0 = Math.min(...xs)
  let x1 = Math.max(...xs)
  let y0 = Math.min(...ys)
  let y1 = Math.max(...ys)
  // frame: pad, keep a 2:1 box, stay inside the 600×420 map
  const pad = 40
  x0 -= pad
  x1 += pad
  y0 -= pad
  y1 += pad
  let w = x1 - x0
  let h = y1 - y0
  if (w / h < 2) {
    const nw = h * 2
    x0 -= (nw - w) / 2
    w = nw
  } else {
    const nh = w / 2
    y0 -= (nh - h) / 2
    h = nh
  }
  x0 = Math.max(0, Math.min(600 - w, x0))
  y0 = Math.max(0, Math.min(420 - h, y0))
  const scale = w / 300
  const { land, hi } = dotPaths()
  const key = stops.join("-")
  const reduced = useReducedMotionPref()

  return (
    <svg viewBox={`${x0} ${y0} ${w} ${h}`} className={cn("block w-full", className)} role="img" aria-label="Маршрут на картата">
      <path d={land} stroke="#fff" strokeOpacity="0.17" strokeWidth={2.4} strokeLinecap="round" />
      <path d={hi} stroke="#5b8ef6" strokeOpacity="0.75" strokeWidth={2.8} strokeLinecap="round" />
      {pts.slice(1).map((b, i) => (
        <g key={`${key}-${i}`}>
          <motion.path
            d={hop(pts[i], b)}
            fill="none"
            stroke="#5b8ef6"
            strokeWidth={2.2 * scale}
            strokeLinecap="round"
            initial={{ pathLength: 0 }}
            animate={{ pathLength: 1 }}
            transition={{ duration: 0.9, delay: 0.15 + i * 0.35, ease: [0.22, 1, 0.36, 1] }}
            strokeDasharray={dashed ? `${4 * scale} ${5 * scale}` : undefined}
          />
          <path d={hop(pts[i], b)} fill="none" stroke="#cfe0ff" strokeWidth={1.4 * scale} className="dash-flow" opacity={0.7} />
        </g>
      ))}
      {pts.map((p, i) => {
        const last = i === pts.length - 1
        const first = i === 0
        return (
          <g key={`${key}-p${i}`}>
            {last && !reduced && (
              <circle cx={p[0]} cy={p[1]} r={7 * scale} fill="#5b8ef6" opacity={0.35}>
                <animate attributeName="r" values={`${5 * scale};${13 * scale}`} dur="2.2s" repeatCount="indefinite" />
                <animate attributeName="opacity" values="0.5;0" dur="2.2s" repeatCount="indefinite" />
              </circle>
            )}
            <circle
              cx={p[0]}
              cy={p[1]}
              r={(first || last ? 4.6 : 3) * scale}
              fill={last ? "#5b8ef6" : first ? "hsl(var(--ink))" : "#fff"}
              stroke={first ? "#fff" : "none"}
              strokeWidth={2 * scale}
            />
            {(first || last) && (
              <text
                x={p[0]}
                y={p[1] + (p[1] - y0 < h * 0.25 ? 18 : -11) * scale}
                textAnchor="middle"
                fill="#fff"
                style={{ font: `700 ${11 * scale}px var(--font-display)`, letterSpacing: "0.05em", paintOrder: "stroke", stroke: "hsl(var(--ink))", strokeWidth: 3 * scale }}
              >
                {CITIES[stops[i]].name.toUpperCase()}
              </text>
            )}
          </g>
        )
      })}
    </svg>
  )
}
