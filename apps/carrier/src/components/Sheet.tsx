import { useEffect, useRef, type ReactNode } from "react"
import { AnimatePresence, motion } from "motion/react"
import { useMedia } from "@/hooks"
import { cn } from "@/lib/cn"

/** Side sheet on wide screens, full-height sheet from the bottom on phones. */
export function Sheet({
  open,
  onClose,
  label,
  children,
  className,
  wide = false,
}: {
  open: boolean
  onClose: () => void
  label: string
  children: ReactNode
  className?: string
  wide?: boolean
}) {
  const desktop = useMedia("(min-width: 768px)")
  const panel = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose()
    }
    window.addEventListener("keydown", onKey)
    const prev = document.body.style.overflow
    document.body.style.overflow = "hidden"
    const id = window.setTimeout(() => panel.current?.focus(), 60)
    return () => {
      window.removeEventListener("keydown", onKey)
      document.body.style.overflow = prev
      window.clearTimeout(id)
    }
  }, [open, onClose])

  return (
    <AnimatePresence>
      {open && (
        <div className="fixed inset-0 z-[60]" role="dialog" aria-modal="true" aria-label={label}>
          <motion.div
            className="absolute inset-0 bg-[hsl(220_40%_6%/0.45)] backdrop-blur-[2px]"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.25 }}
            onClick={onClose}
          />
          <motion.div
            ref={panel}
            tabIndex={-1}
            className={cn(
              "absolute flex flex-col overflow-hidden bg-background shadow-float outline-none",
              desktop
                ? cn("inset-y-0 right-0 w-full border-l", wide ? "max-w-[40rem]" : "max-w-[34rem]")
                : "inset-x-0 bottom-0 top-[max(env(safe-area-inset-top,0px),0.75rem)] rounded-t-xl",
              className,
            )}
            initial={desktop ? { x: "100%" } : { y: "100%" }}
            animate={desktop ? { x: 0 } : { y: 0 }}
            exit={desktop ? { x: "100%" } : { y: "100%" }}
            transition={{ type: "spring", stiffness: 340, damping: 36, mass: 0.9 }}
          >
            {children}
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  )
}

export function SheetHeader({ eyebrow, title, onClose, children }: { eyebrow?: ReactNode; title: ReactNode; onClose: () => void; children?: ReactNode }) {
  return (
    <div className="relative shrink-0 border-b bg-card px-5 pb-5 pt-5 sm:px-7">
      <div className="flex items-start justify-between gap-4">
        <div className="min-w-0">
          {eyebrow && <div className="eyebrow text-muted-foreground">{eyebrow}</div>}
          <h2 className="display mt-2 text-[1.75rem] font-bold sm:text-[2rem]">{title}</h2>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="-mr-2 grid h-11 w-11 shrink-0 place-items-center rounded-md text-2xl leading-none text-muted-foreground transition-colors hover:bg-muted hover:text-foreground"
          aria-label="Затвори"
        >
          ×
        </button>
      </div>
      {children}
    </div>
  )
}
