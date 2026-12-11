import { forwardRef, type ButtonHTMLAttributes, type ReactNode } from "react"
import { motion } from "motion/react"
import NumberFlow from "@number-flow/react"
import { cn } from "@/lib/cn"
import type { RequesterType } from "@/data"

type Variant = "primary" | "ink" | "outline" | "ghost" | "onInk"

const VARIANTS: Record<Variant, string> = {
  primary: "bg-primary text-primary-foreground hover:brightness-110 shadow-[0_1px_0_hsl(0_0%_100%/0.18)_inset]",
  ink: "bg-ink text-ink-foreground hover:bg-ink-raised",
  outline: "border border-border bg-card text-foreground hover:border-foreground/40",
  ghost: "text-foreground/75 hover:bg-muted hover:text-foreground",
  onInk: "border border-white/15 text-white/85 hover:border-white/40 hover:text-white",
}

export const Button = forwardRef<
  HTMLButtonElement,
  ButtonHTMLAttributes<HTMLButtonElement> & { variant?: Variant; size?: "sm" | "md" | "lg" }
>(function Button({ variant = "primary", size = "md", className, children, ...rest }, ref) {
  return (
    <button
      ref={ref}
      type="button"
      className={cn(
        "relative inline-flex select-none items-center justify-center gap-2 whitespace-nowrap rounded-md font-semibold tracking-tight transition-[background-color,border-color,color,filter,transform] duration-200 ease-instrument active:scale-[0.97] disabled:pointer-events-none disabled:opacity-45",
        size === "sm" && "h-9 px-3 text-sm",
        size === "md" && "h-11 px-4 text-[0.9375rem]",
        size === "lg" && "h-12 px-5 text-base",
        VARIANTS[variant],
        className,
      )}
      {...rest}
    >
      {children}
    </button>
  )
})

export function RequesterTag({ type, className }: { type: RequesterType; className?: string }) {
  return type === "dealer" ? (
    <span className={cn("tag border-foreground bg-foreground text-background", className)}>Автокъща</span>
  ) : (
    <span className={cn("tag text-foreground/70", className)}>Частно лице</span>
  )
}

export function Verified({ className }: { className?: string }) {
  return (
    <span className={cn("inline-flex items-center gap-1 text-[0.8125rem] font-semibold text-primary", className)} title="Проверена от Autolensio">
      <svg viewBox="0 0 12 12" className="h-3 w-3" aria-hidden="true">
        <path d="M2.5 6.2 5 8.6 9.6 3.6" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
      проверена
    </span>
  )
}

/** Segmented control with a sliding pill (shared layout). */
export function Segmented<T extends string>({
  options,
  value,
  onChange,
  id,
  tone = "paper",
  className,
}: {
  options: { id: T; label: ReactNode; count?: number }[]
  value: T
  onChange: (v: T) => void
  id: string
  tone?: "paper" | "ink"
  className?: string
}) {
  const ink = tone === "ink"
  return (
    <div
      role="tablist"
      className={cn(
        "relative inline-flex max-w-full items-center gap-0.5 overflow-x-auto rounded-md border p-1 no-scrollbar",
        ink ? "border-white/15" : "border-border bg-card",
        className,
      )}
    >
      {options.map((o) => {
        const on = o.id === value
        return (
          <button
            key={o.id}
            type="button"
            role="tab"
            aria-selected={on}
            onClick={() => onChange(o.id)}
            className={cn(
              "relative isolate flex h-9 shrink-0 items-center gap-1.5 rounded-[5px] px-3 text-sm font-semibold transition-colors",
              on ? (ink ? "text-ink" : "text-background") : ink ? "text-white/60 hover:text-white" : "text-muted-foreground hover:text-foreground",
            )}
          >
            {on && (
              <motion.span
                layoutId={`seg-${id}`}
                className={cn("absolute inset-0 -z-10 rounded-[5px]", ink ? "bg-white" : "bg-foreground")}
                transition={{ type: "spring", stiffness: 520, damping: 40 }}
              />
            )}
            {o.label}
            {o.count !== undefined && (
              <span className={cn("figure text-[0.8125rem] font-bold", on ? "opacity-70" : "opacity-55")}>
                <NumberFlow value={o.count} />
              </span>
            )}
          </button>
        )
      })}
    </div>
  )
}

/** One-tap +/- for free spots (the API's PATCH /free-spots). */
export function Stepper({
  value,
  min = 0,
  max,
  onChange,
  label,
  tone = "paper",
  size = "md",
}: {
  value: number
  min?: number
  max: number
  onChange: (n: number) => void
  label: string
  tone?: "paper" | "ink"
  size?: "md" | "lg"
}) {
  const ink = tone === "ink"
  const btn = cn(
    "grid place-items-center rounded-md border text-lg font-semibold leading-none transition-[background-color,border-color,transform] duration-200 active:scale-90 disabled:opacity-30",
    size === "lg" ? "h-12 w-12" : "h-11 w-11",
    ink ? "border-white/15 text-white hover:border-white/45 hover:bg-white/5" : "border-border bg-card hover:border-foreground/40",
  )
  return (
    <div className="flex items-center gap-2" role="group" aria-label={label}>
      <button type="button" className={btn} onClick={() => onChange(value - 1)} disabled={value <= min} aria-label="Едно място по-малко">
        −
      </button>
      <span className={cn("figure min-w-[2.6ch] text-center font-bold", size === "lg" ? "text-[2.5rem] leading-none" : "text-[2rem] leading-none")}>
        <NumberFlow value={value} />
      </span>
      <button type="button" className={btn} onClick={() => onChange(value + 1)} disabled={value >= max} aria-label="Едно място повече">
        +
      </button>
    </div>
  )
}

export function Switch({ on, onChange, label, tone = "paper" }: { on: boolean; onChange: (v: boolean) => void; label: string; tone?: "paper" | "ink" }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={on}
      aria-label={label}
      onClick={() => onChange(!on)}
      className={cn(
        "relative inline-flex h-6 w-11 shrink-0 items-center rounded-full border transition-colors duration-300",
        on ? "border-primary bg-primary" : tone === "ink" ? "border-white/25 bg-white/10" : "border-border bg-muted",
      )}
    >
      <motion.span
        className="absolute left-0.5 h-[18px] w-[18px] rounded-full bg-white shadow-sm"
        animate={{ x: on ? 20 : 0 }}
        transition={{ type: "spring", stiffness: 600, damping: 34 }}
      />
    </button>
  )
}

export function Money({ value, className }: { value: number; className?: string }) {
  return (
    <span className={cn("whitespace-nowrap", className)}>
      <NumberFlow value={value} locales="bg-BG" format={{ maximumFractionDigits: 0 }} suffix={" €"} />
    </span>
  )
}

export function Num({ value, className, suffix }: { value: number; className?: string; suffix?: string }) {
  return (
    <span className={cn("whitespace-nowrap", className)}>
      <NumberFlow value={value} locales="bg-BG" suffix={suffix} />
    </span>
  )
}

export function CountryCode({ code, className }: { code: string; className?: string }) {
  return <span className={cn("city-code", className)}>{code}</span>
}
