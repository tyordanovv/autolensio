import { useEffect } from "react"
import { AnimatePresence, motion } from "motion/react"
import { useStore, type Toast } from "@/store"

const LIFE = 6500

export function Toasts() {
  const { state } = useStore()
  return (
    <div
      aria-live="polite"
      className="pointer-events-none fixed inset-x-3 bottom-[calc(env(safe-area-inset-bottom,0px)+5.25rem)] z-50 flex flex-col items-stretch gap-2 sm:inset-x-auto sm:right-6 sm:w-[23rem] lg:bottom-6 lg:left-[calc(15.5rem+1.5rem)] lg:right-auto"
    >
      <AnimatePresence initial={false}>
        {state.toasts.map((t) => (
          <ToastCard key={t.id} toast={t} />
        ))}
      </AnimatePresence>
    </div>
  )
}

function ToastCard({ toast }: { toast: Toast }) {
  const { dispatch } = useStore()
  useEffect(() => {
    const id = window.setTimeout(() => dispatch({ type: "dismiss", id: toast.id }), LIFE)
    return () => window.clearTimeout(id)
  }, [toast.id, dispatch])

  return (
    <motion.div
      layout
      initial={{ opacity: 0, y: 18, scale: 0.96 }}
      animate={{ opacity: 1, y: 0, scale: 1 }}
      exit={{ opacity: 0, x: 40, transition: { duration: 0.2 } }}
      transition={{ type: "spring", stiffness: 420, damping: 32 }}
      className="pointer-events-auto relative w-full overflow-hidden rounded-lg border border-white/10 bg-ink text-ink-foreground shadow-float"
      role="status"
    >
      <div className="flex items-start gap-3 px-4 py-3.5">
        <span className="mt-1.5 h-2 w-2 shrink-0 rounded-full bg-signal pulse-dot" aria-hidden="true" />
        <div className="min-w-0 flex-1">
          <p className="text-[0.9375rem] font-semibold leading-snug">{toast.title}</p>
          {toast.body && <p className="mt-0.5 text-[0.875rem] leading-snug text-white/65">{toast.body}</p>}
          {toast.action && (
            <button
              type="button"
              onClick={() => {
                dispatch(toast.action!.act)
                dispatch({ type: "dismiss", id: toast.id })
              }}
              className="group mt-2 inline-flex items-center gap-1 text-[0.875rem] font-semibold text-signal"
            >
              <span className="rule-link">{toast.action.label}</span>
              <span aria-hidden="true" className="transition-transform duration-300 group-hover:translate-x-0.5">
                →
              </span>
            </button>
          )}
        </div>
        <button
          type="button"
          onClick={() => dispatch({ type: "dismiss", id: toast.id })}
          className="-mr-1 -mt-0.5 grid h-8 w-8 shrink-0 place-items-center rounded-md text-white/45 transition-colors hover:bg-white/10 hover:text-white"
          aria-label="Затвори"
        >
          ×
        </button>
      </div>
      <motion.span
        aria-hidden="true"
        className="absolute bottom-0 left-0 h-px w-full origin-left bg-signal/70"
        initial={{ scaleX: 1 }}
        animate={{ scaleX: 0 }}
        transition={{ duration: LIFE / 1000, ease: "linear" }}
      />
    </motion.div>
  )
}
