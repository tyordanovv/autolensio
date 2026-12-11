import { motion } from "motion/react"
import type { Req, Trip } from "@/data"
import { ago, fmtDayWd, fmtRange, money } from "@/lib/format"
import { cn } from "@/lib/cn"
import { useStore } from "@/store"
import { RequesterTag, Verified } from "./ui"
import { RouteInline } from "./RouteBits"

/**
 * One load on the board. Wide screens: a ruled row with columns; phones: a stacked card.
 * Hovering a row lights its pin and route on the map.
 */
export function RequestRow({ req, trip, now, compact = false }: { req: Req; trip?: Trip; now: number; compact?: boolean }) {
  const { state, dispatch } = useStore()
  const active = state.selectedReq === req.id || state.hoverReq === req.id
  const offered = req.status === "offered"

  return (
    <motion.li
      layout="position"
      initial={req.fresh ? { opacity: 0, y: -16 } : false}
      animate={{ opacity: 1, y: 0 }}
      exit={{ opacity: 0, x: 24 }}
      transition={{ type: "spring", stiffness: 380, damping: 34 }}
      className="relative"
    >
      <button
        type="button"
        data-active={active}
        onClick={() => dispatch({ type: "select", id: req.id })}
        onPointerEnter={() => dispatch({ type: "hover", req: req.id })}
        onPointerLeave={() => dispatch({ type: "hover", req: null })}
        onFocus={() => dispatch({ type: "hover", req: req.id })}
        onBlur={() => dispatch({ type: "hover", req: null })}
        className={cn(
          "group relative grid w-full gap-x-6 gap-y-2.5 border-b px-4 py-4 text-left transition-colors duration-300 sm:px-5",
          "grid-cols-[minmax(0,1fr)_auto] @[38rem]:grid-cols-[minmax(0,1fr)_minmax(0,1.25fr)_8.5rem]",
          !compact && "@[60rem]:grid-cols-[minmax(0,0.95fr)_minmax(0,1.05fr)_minmax(0,1.35fr)_8.5rem]",
          active ? "bg-primary/[0.06]" : "hover:bg-foreground/[0.025]",
          offered && "bg-muted/60",
        )}
      >
        {/* blue rule on the active row */}
        <span
          aria-hidden="true"
          className={cn(
            "absolute inset-y-0 left-0 w-[3px] origin-top bg-primary transition-transform duration-300 ease-instrument",
            active ? "scale-y-100" : "scale-y-0",
          )}
        />
        {req.fresh && (
          <motion.span
            aria-hidden="true"
            className="pointer-events-none absolute inset-0 bg-primary/15"
            initial={{ opacity: 1 }}
            animate={{ opacity: 0 }}
            transition={{ duration: 2.4, ease: "easeOut", delay: 0.3 }}
          />
        )}

        {/* who + what */}
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
            <RequesterTag type={req.requester.type} />
            <span className="truncate text-[0.9375rem] font-semibold">{req.requester.name}</span>
            {req.requester.verified && <Verified />}
            {req.fresh && <span className="tag border-primary bg-primary text-primary-foreground">нова</span>}
          </div>
          <p className="mt-1.5 truncate text-[0.9375rem]">
            <span className="font-semibold">{req.car.name}</span>
            <span className="text-muted-foreground">
              {" "}
              · {req.car.year}
              {req.qty > 1 && <span className="font-semibold text-foreground"> · {req.qty} коли</span>}
              {!req.car.runs && <span> · не е в движение</span>}
            </span>
          </p>
        </div>

        {/* price: top-right on phones, last column on wide screens */}
        <div className="text-right @[38rem]:order-last">
          <p className="figure whitespace-nowrap text-[1.375rem] font-bold leading-none">
            {offered && req.offer ? money(req.offer.price) : req.budget ? money(req.budget) : <span className="text-[1.0625rem] text-muted-foreground">чака оферти</span>}
          </p>
          <p className="mt-1.5 whitespace-nowrap text-[0.8125rem] text-muted-foreground">
            {offered ? <span className="font-semibold text-primary">оферта изпратена</span> : req.budget ? (req.qty > 1 ? "на кола" : "предлага") : ago(req.postedAt, now)}
          </p>
        </div>

        {/* route + match */}
        <div className={cn("col-span-2 min-w-0 @[38rem]:col-span-1", !compact && "@[60rem]:col-start-2 @[60rem]:row-start-1")}>
          <RouteInline from={req.from} to={req.to} />
          <p className="mt-1.5 flex flex-wrap items-center gap-x-2 text-[0.8125rem]">
            {trip ? (
              <span className="inline-flex items-center gap-1.5 font-semibold text-primary">
                <span className="h-1.5 w-1.5 rounded-full bg-primary" />
                {offered ? "в курса" : "по курса"} {fmtDayWd(trip.depart)}
              </span>
            ) : (
              <span className="text-muted-foreground">извън маршрутите ти</span>
            )}
            <span className="text-muted-foreground">· вземане {fmtRange(req.pickFrom, req.pickTo)}</span>
          </p>
        </div>

        {!compact && (
          <div className="hidden min-w-0 @[60rem]:col-start-3 @[60rem]:row-start-1 @[60rem]:block">
            <p className="line-clamp-2 text-[0.875rem] leading-snug text-muted-foreground">{req.note}</p>
            <p className="mt-1 text-[0.8125rem] text-muted-foreground/80">{ago(req.postedAt, now)}</p>
          </div>
        )}

      </button>
    </motion.li>
  )
}
