import { motion } from "motion/react"
import { cc, cityName, type CityId } from "@/data"
import { cn } from "@/lib/cn"

/** From → to on one line, with a dashed track a dot runs along when the row is hovered. */
export function RouteInline({ from, to, className, strong = false }: { from: CityId; to: CityId; className?: string; strong?: boolean }) {
  return (
    <div className={cn("flex min-w-0 items-center gap-2.5", className)}>
      <span className="min-w-0 shrink truncate">
        <span className={cn("font-semibold", strong && "text-[1.0625rem]")}>{cityName(from)}</span>{" "}
        <span className="city-code">{cc(from)}</span>
      </span>
      <span className="relative h-3 min-w-[2.5rem] flex-1 text-foreground/30" aria-hidden="true">
        <span className="route-track absolute inset-x-0 top-1/2 h-px -translate-y-1/2" />
        <span className="absolute left-0 top-1/2 h-1.5 w-1.5 -translate-y-1/2 rounded-full border border-foreground/50 bg-card" />
        <span className="route-runner absolute top-1/2 h-2 w-2 -translate-y-1/2 rounded-full bg-primary" />
        <span className="absolute right-0 top-1/2 h-0 w-0 -translate-y-1/2 border-y-[4px] border-l-[6px] border-y-transparent border-l-foreground/45" />
      </span>
      <span className="min-w-0 shrink truncate text-right">
        <span className={cn("font-semibold", strong && "text-[1.0625rem]")}>{cityName(to)}</span>{" "}
        <span className="city-code">{cc(to)}</span>
      </span>
    </div>
  )
}

/** A trip's stops as a line of stations: origin hollow, transit small, destination blue. */
export function StopsLine({
  stops,
  tone = "paper",
  progress,
  className,
  animate = false,
}: {
  stops: CityId[]
  tone?: "paper" | "ink"
  /** in transit: share of the route driven */
  progress?: number
  className?: string
  animate?: boolean
}) {
  const ink = tone === "ink"
  const n = stops.length
  return (
    <div className={cn("relative pb-1 pt-1", className)}>
      <div className="relative mx-[6px] h-3">
        <span className={cn("absolute inset-x-0 top-1/2 h-px -translate-y-1/2", ink ? "bg-white/20" : "bg-foreground/15")} />
        <motion.span
          className={cn("absolute left-0 top-1/2 h-[2px] -translate-y-1/2 origin-left", ink ? "bg-signal" : "bg-primary")}
          initial={animate ? { scaleX: 0 } : false}
          animate={{ scaleX: 1 }}
          transition={{ duration: 1.1, ease: [0.22, 1, 0.36, 1] }}
          style={{ width: progress !== undefined ? `${progress * 100}%` : "100%", opacity: progress !== undefined ? 1 : 0.55 }}
        />
        {progress !== undefined && (
          <span
            className={cn("absolute top-1/2 h-3 w-3 -translate-x-1/2 -translate-y-1/2 rounded-full pulse-dot", ink ? "bg-signal" : "bg-primary")}
            style={{ left: `${progress * 100}%` }}
          />
        )}
        {stops.map((s, i) => {
          const first = i === 0
          const last = i === n - 1
          return (
            <span
              key={s + i}
              className={cn(
                "absolute top-1/2 -translate-x-1/2 -translate-y-1/2 rounded-full",
                last
                  ? cn("h-3 w-3", ink ? "bg-signal" : "bg-primary")
                  : first
                    ? cn("h-3 w-3 border-2", ink ? "border-white bg-ink" : "border-foreground bg-card")
                    : cn("h-2 w-2", ink ? "bg-white/70" : "bg-foreground/60"),
              )}
              style={{ left: `${first ? 0 : last ? 100 : ((i + 0.5) / n) * 100}%` }}
            />
          )
        })}
      </div>
      <div className="mt-2 grid" style={{ gridTemplateColumns: `repeat(${n}, minmax(0, 1fr))` }}>
        {stops.map((s, i) => (
          <span
            key={s + i}
            className={cn(
              "min-w-0 truncate text-[0.8125rem] leading-tight",
              i === 0 ? "text-left" : i === n - 1 ? "text-right" : "text-center",
              i === 0 || i === n - 1 ? (ink ? "font-semibold text-white" : "font-semibold") : ink ? "text-white/60" : "text-muted-foreground",
            )}
          >
            {cityName(s)}
            {(i === 0 || i === n - 1) && <span className="city-code"> {cc(s)}</span>}
          </span>
        ))}
      </div>
    </div>
  )
}
