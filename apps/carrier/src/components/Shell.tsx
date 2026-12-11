import { useEffect, useRef, useState, type ReactNode } from "react"
import { motion } from "motion/react"
import NumberFlow from "@number-flow/react"
import { cn } from "@/lib/cn"
import { countdown, fmtDayWd } from "@/lib/format"
import { dayAt } from "@/lib/format"
import { routeLabel } from "@/data"
import { useNow, spotlight, type View } from "@/hooks"
import { useStore } from "@/store"
import { useDerived } from "@/selectors"
import { Logo, CarrierMark } from "./Logo"
import { MiniDeck } from "./Deck"

const NAV: { id: View; label: string }[] = [
  { id: "overview", label: "Табло" },
  { id: "requests", label: "Заявки" },
  { id: "trips", label: "Моите курсове" },
]

function initials(name: string) {
  const words = name.replace(/\b(ЕООД|ООД|ЕТ|АД|ЕАД)\b/g, "").trim().split(/\s+/)
  return (words[0]?.[0] ?? "А") + (words[1]?.[0] ?? "")
}

export function Sidebar({ view, go }: { view: View; go: (v: View) => void }) {
  const { state } = useStore()
  const d = useDerived()
  const counts: Partial<Record<View, number>> = { requests: d.matched.length, trips: d.upcoming.length }
  const next = d.upcoming[0]
  const now = useNow(30_000)

  return (
    <aside
      onPointerMove={spotlight}
      className="fixed inset-y-0 left-0 z-40 hidden w-[15.5rem] flex-col overflow-hidden bg-ink text-ink-foreground lg:flex"
    >
      <div aria-hidden="true" className="grid-fine absolute inset-0" />
      <div aria-hidden="true" className="grid-spotlight absolute inset-0" />

      <div className="relative px-6 pb-8 pt-7">
        <a href="#overview" onClick={() => go("overview")} aria-label="Autolensio за превозвачи - табло">
          <Logo />
        </a>
      </div>

      <nav className="relative px-3" aria-label="Основна навигация">
        <ul className="grid gap-0.5">
          {NAV.map((item) => {
            const on = view === item.id
            return (
              <li key={item.id}>
                <a
                  href={`#${item.id}`}
                  onClick={(e) => {
                    e.preventDefault()
                    go(item.id)
                  }}
                  aria-current={on ? "page" : undefined}
                  className={cn(
                    "relative flex h-11 items-center justify-between rounded-md px-3 text-[0.9375rem] font-semibold transition-colors",
                    on ? "text-white" : "text-white/55 hover:text-white",
                  )}
                >
                  {on && (
                    <motion.span
                      layoutId="nav-pill"
                      className="absolute inset-0 rounded-md bg-white/[0.08]"
                      transition={{ type: "spring", stiffness: 500, damping: 40 }}
                    >
                      <span className="absolute inset-y-2 left-0 w-[2px] rounded-full bg-signal" />
                    </motion.span>
                  )}
                  <span className="relative">{item.label}</span>
                  {counts[item.id] !== undefined && (
                    <span className={cn("figure relative text-[0.875rem] font-bold", on ? "text-signal" : "text-white/40")}>
                      <NumberFlow value={counts[item.id]!} />
                    </span>
                  )}
                </a>
              </li>
            )
          })}
        </ul>
      </nav>

      {next && (
        <div className="relative mx-6 mt-8 border-t border-white/10 pt-5">
          <p className="eyebrow text-white/45">Следващ курс</p>
          <p className="mt-2 text-[0.9375rem] font-semibold leading-snug">{routeLabel(next.stops)}</p>
          <p className="mt-1 text-[0.8125rem] text-white/55">
            {fmtDayWd(next.depart)} · след {countdown(dayAt(next.depart).getTime() + 7 * 3600_000 - now)}
          </p>
          <MiniDeck free={next.free} capacity={next.capacity} tone="ink" className="mt-3" />
        </div>
      )}

      <div className="relative mt-auto px-4 pb-5">
        <CompanyCard name={state.company} />
      </div>
    </aside>
  )
}

function CompanyCard({ name }: { name: string }) {
  const { dispatch } = useStore()
  const [editing, setEditing] = useState(false)
  const [draft, setDraft] = useState(name)
  const input = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (editing) input.current?.select()
  }, [editing])
  const save = () => {
    dispatch({ type: "company", name: draft })
    setEditing(false)
  }
  return (
    <div className="rounded-lg border border-white/10 bg-white/[0.035] p-3">
      <div className="flex items-center gap-3">
        <span className="figure grid h-10 w-10 shrink-0 place-items-center rounded-md bg-primary text-[0.9375rem] font-bold uppercase text-white">
          {initials(name)}
        </span>
        <div className="min-w-0 flex-1">
          {editing ? (
            <form
              onSubmit={(e) => {
                e.preventDefault()
                save()
              }}
            >
              <label htmlFor="company-name" className="sr-only">
                Име на фирмата
              </label>
              <input
                id="company-name"
                ref={input}
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                onBlur={save}
                maxLength={40}
                className="h-8 w-full rounded border border-white/25 bg-transparent px-2 text-[0.875rem] font-semibold text-white outline-none focus:border-signal"
              />
            </form>
          ) : (
            <button
              type="button"
              onClick={() => {
                setDraft(name)
                setEditing(true)
              }}
              className="line-clamp-2 block w-full text-left text-[0.875rem] font-semibold leading-snug text-white hover:text-signal-soft"
              title="Смени името за демото"
            >
              {name}
            </button>
          )}
          <p className="mt-0.5 flex items-center gap-1 text-[0.75rem] text-signal">
            <svg viewBox="0 0 12 12" className="h-3 w-3" aria-hidden="true">
              <path d="M2.5 6.2 5 8.6 9.6 3.6" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
            </svg>
            Проверен превозвач
          </p>
        </div>
      </div>
      <p className="mt-3 border-t border-white/10 pt-2.5 text-[0.75rem] leading-snug text-white/45">Демо с примерни данни. Докосни името, за да го смениш.</p>
    </div>
  )
}

export function MobileTop() {
  const { state, dispatch } = useStore()
  return (
    <header className="sticky top-0 z-40 flex h-14 items-center justify-between border-b border-white/10 bg-ink px-4 text-ink-foreground lg:hidden">
      <a href="#overview" aria-label="Autolensio за превозвачи - табло">
        <Logo compact />
      </a>
      <div className="flex items-center gap-2">
        <span className="eyebrow text-signal">за превозвачи</span>
        <button
          type="button"
          onClick={() => dispatch({ type: "composer", open: true })}
          className="figure grid h-9 w-9 place-items-center rounded-md bg-primary text-[0.875rem] font-bold uppercase text-white"
          aria-label={`${state.company} - публикувай свободни места`}
        >
          {initials(state.company)}
        </button>
      </div>
    </header>
  )
}

export function MobileTabs({ view, go }: { view: View; go: (v: View) => void }) {
  const { dispatch } = useStore()
  const d = useDerived()
  const counts: Partial<Record<View, number>> = { requests: d.matched.length, trips: d.upcoming.length }
  const items = NAV
  return (
    <nav
      className="fixed inset-x-0 bottom-0 z-40 border-t border-white/10 bg-ink/95 pb-[env(safe-area-inset-bottom)] text-ink-foreground backdrop-blur-md lg:hidden"
      aria-label="Основна навигация"
    >
      <ul className="mx-auto grid h-16 max-w-md grid-cols-4 items-center px-2">
        {items.slice(0, 2).map((item) => (
          <TabItem key={item.id} item={item} on={view === item.id} count={counts[item.id]} go={go} />
        ))}
        <li className="grid place-items-center">
          <button
            type="button"
            onClick={() => dispatch({ type: "composer", open: true })}
            className="grid h-12 w-12 place-items-center rounded-full bg-primary text-2xl leading-none text-white shadow-[0_8px_24px_-8px_hsl(220_90%_48%/0.8)] transition-transform active:scale-90"
            aria-label="Публикувай свободни места"
          >
            +
          </button>
        </li>
        {items.slice(2).map((item) => (
          <TabItem key={item.id} item={item} on={view === item.id} count={counts[item.id]} go={go} />
        ))}
      </ul>
    </nav>
  )
}

function TabItem({ item, on, count, go }: { item: { id: View; label: string }; on: boolean; count?: number; go: (v: View) => void }) {
  return (
    <li className="relative h-full">
      <a
        href={`#${item.id}`}
        onClick={(e) => {
          e.preventDefault()
          go(item.id)
        }}
        aria-current={on ? "page" : undefined}
        className={cn("relative flex h-full flex-col items-center justify-center gap-0.5 text-[0.75rem] font-semibold", on ? "text-white" : "text-white/50")}
      >
        {on && <motion.span layoutId="tab-line" className="absolute inset-x-5 top-0 h-[2px] rounded-full bg-signal" />}
        {count !== undefined ? (
          <span className={cn("figure text-[1.125rem] font-bold leading-none", on ? "text-signal" : "text-white/70")}>
            <NumberFlow value={count} />
          </span>
        ) : (
          <CarrierMark className="h-[1.125rem] w-[1.125rem]" />
        )}
        <span className="truncate">{item.label}</span>
      </a>
    </li>
  )
}

export function PageHeader({ eyebrow, title, sub, actions, className }: { eyebrow?: ReactNode; title: ReactNode; sub?: ReactNode; actions?: ReactNode; className?: string }) {
  return (
    <header className={cn("flex flex-wrap items-end justify-between gap-x-8 gap-y-5", className)}>
      <div className="min-w-0 max-w-[54rem]">
        {eyebrow && <div className="eyebrow text-muted-foreground">{eyebrow}</div>}
        <h1 className="display mt-2.5 text-[clamp(2rem,3.3vw,3rem)] font-bold">{title}</h1>
        {sub && <div className="mt-3 text-[1rem] leading-relaxed text-muted-foreground sm:text-[1.0625rem]">{sub}</div>}
      </div>
      {actions && <div className="hidden shrink-0 flex-wrap items-center gap-2.5 lg:flex">{actions}</div>}
    </header>
  )
}
