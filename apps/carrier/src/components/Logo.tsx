import { useId } from "react"
import { cn } from "@/lib/cn"

/**
 * The Autolensio mark, carrier edition: the same lens-ring "a" and stem, but the blue
 * iris is in motion - a dot with a tapering trail, a car travelling its route. On hover
 * (inside a .group) the iris rolls forward. Ring and stem take the current text colour.
 */
export function CarrierMark({ className, iris = "#4781F5" }: { className?: string; iris?: string }) {
  const gid = `trail${useId().replace(/[^a-zA-Z0-9_-]/g, "")}`
  return (
    <svg viewBox="0 0 64 64" className={className} aria-hidden="true" focusable="false">
      <defs>
        <linearGradient id={gid} x1="18" x2="32" y1="0" y2="0" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor={iris} stopOpacity="0" />
          <stop offset="1" stopColor={iris} stopOpacity="0.85" />
        </linearGradient>
      </defs>
      <path fill="currentColor" d="M8 32a22 22 0 1 1 44 0a22 22 0 1 1-44 0ZM17 32a13 13 0 1 0 26 0a13 13 0 1 0-26 0Z" />
      <rect fill="currentColor" x="47" y="10" width="9" height="44" rx="2" />
      <path className="mark-trail" fill={`url(#${gid})`} d="M18.5 31.3 L32 26.5 V37.5 L18.5 32.7Z" />
      <circle className="mark-iris" fill={iris} cx="32" cy="32" r="5.5" />
    </svg>
  )
}

/** Lockup: mark + live-text wordmark + the carrier qualifier. */
export function Logo({ className, compact = false }: { className?: string; compact?: boolean }) {
  return (
    <span className={cn("group flex items-center gap-2.5 text-ink-foreground", className)}>
      <CarrierMark className={cn("shrink-0", compact ? "h-7 w-7" : "h-8 w-8")} />
      <span className="leading-none">
        <span
          className={cn("block font-extrabold tracking-[-0.03em]", compact ? "text-[1.15rem]" : "text-[1.3rem]")}
          style={{ fontFamily: "Manrope, 'Sofia Sans', system-ui, sans-serif" }}
        >
          autolensio
        </span>
        {!compact && <span className="eyebrow mt-1 block text-signal">за превозвачи</span>}
      </span>
    </span>
  )
}
