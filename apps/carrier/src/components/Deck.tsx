import { AnimatePresence, motion } from "motion/react"
import { cn } from "@/lib/cn"

/*
 * The car transporter, side view: two decks of four. Taken places carry a car
 * silhouette; free places are the dashed blue slots dealers see in search. Cars fill
 * the lower deck from the cab backwards, then the upper deck.
 */

const SLOT_X = [14, 92, 170, 248]
const LOWER_Y = 114
const UPPER_Y = 66

// slot order k -> [deck baseline, x]
function slotPos(k: number): [number, number] {
  const deck = k < 4 ? LOWER_Y : UPPER_Y
  const i = 3 - (k % 4)
  return [deck, SLOT_X[i]]
}

const CAR_BODY =
  "M3 -6 Q3 -12 9 -13 L20 -14.5 Q27 -24 37 -25 L44 -25 Q53 -25 59 -16 L63 -15 Q67 -14 67.5 -10 L68 -6 Q68 -4 66 -4 L5 -4 Q3 -4 3 -6 Z"
const CAR_GLASS = "M23.5 -15 Q29 -22.5 37 -23 L43 -23 Q50 -23 55 -16 Z"

export function Deck({
  capacity = 8,
  free,
  tone = "paper",
  interactive = false,
  onSlot,
  className,
}: {
  capacity?: number
  free: number
  tone?: "paper" | "ink"
  interactive?: boolean
  onSlot?: (k: number) => void
  className?: string
}) {
  const ink = tone === "ink"
  const taken = Math.max(0, capacity - free)
  const structure = ink ? "hsl(0 0% 100% / 0.3)" : "hsl(var(--foreground) / 0.32)"
  const carFill = ink ? "hsl(0 0% 100% / 0.86)" : "hsl(var(--foreground) / 0.86)"
  const glass = ink ? "hsl(var(--ink))" : "hsl(var(--card))"
  const freeColor = ink ? "hsl(var(--signal))" : "hsl(var(--primary))"

  return (
    <svg
      viewBox="0 0 400 150"
      className={cn("block w-full", className)}
      role="img"
      aria-label={`Автовоз: ${taken} заети и ${free} свободни места`}
    >
      {/* ground */}
      <line x1="0" x2="400" y1="140.5" y2="140.5" stroke={structure} strokeDasharray="2 5" />

      {/* decks, posts, chassis */}
      <rect x="10" y={UPPER_Y} width="316" height="3" rx="1" fill={structure} />
      <rect x="10" y={LOWER_Y} width="316" height="4" rx="1" fill={structure} />
      <rect x="10" y={UPPER_Y} width="3" height={LOWER_Y - UPPER_Y} fill={structure} />
      <rect x="165" y={UPPER_Y} width="3" height={LOWER_Y - UPPER_Y} fill={structure} />
      <rect x="323" y={UPPER_Y} width="3" height={LOWER_Y - UPPER_Y} fill={structure} />
      <rect x="30" y="118" width="300" height="5" rx="1.5" fill={structure} />

      {/* cab */}
      <path
        d="M330 120 V58 Q330 52 336 52 H366 Q371 52 374 56 L390 80 Q392 83 392 87 V120 Z"
        fill={ink ? "hsl(0 0% 100% / 0.16)" : "hsl(var(--foreground) / 0.12)"}
        stroke={structure}
      />
      <path d="M337 60 H364 Q367 60 369 63 L381 80 H337 Z" fill={freeColor} opacity={0.22} />
      <rect x="330" y="116" width="62" height="5" rx="1.5" fill={structure} />

      {/* wheels */}
      {[62, 88, 262, 288, 366].map((x) => (
        <g key={x}>
          <circle cx={x} cy="130" r="10" fill={ink ? "hsl(var(--ink))" : "hsl(var(--card))"} stroke={structure} strokeWidth="3" />
          <circle cx={x} cy="130" r="2.5" fill={structure} />
        </g>
      ))}

      {/* places */}
      {Array.from({ length: capacity }, (_, k) => {
        const [deckY, x] = slotPos(k)
        const isTaken = k < taken
        return (
          <g
            key={k}
            transform={`translate(${x} ${deckY})`}
            onClick={interactive ? () => onSlot?.(k) : undefined}
            style={{ cursor: interactive ? "pointer" : undefined }}
          >
            {/* hit area */}
            {interactive && <rect x="0" y="-30" width="74" height="30" fill="transparent" />}
            <AnimatePresence initial={false} mode="popLayout">
              {isTaken ? (
                <motion.g
                  key="car"
                  initial={{ x: -26, opacity: 0 }}
                  animate={{ x: 0, opacity: 1 }}
                  exit={{ x: 30, opacity: 0 }}
                  transition={{ type: "spring", stiffness: 320, damping: 26, delay: 0.02 * (k % 4) }}
                >
                  <path d={CAR_BODY} fill={carFill} />
                  <path d={CAR_GLASS} fill={glass} opacity={0.75} />
                  <circle cx="17" cy="-4" r="5" fill={carFill} stroke={glass} strokeWidth="1.5" />
                  <circle cx="54" cy="-4" r="5" fill={carFill} stroke={glass} strokeWidth="1.5" />
                </motion.g>
              ) : (
                <motion.g
                  key="free"
                  initial={{ opacity: 0, scale: 0.85 }}
                  animate={{ opacity: 1, scale: 1 }}
                  exit={{ opacity: 0, scale: 0.85 }}
                  transition={{ duration: 0.35, ease: [0.22, 1, 0.36, 1] }}
                >
                  <rect
                    x="2"
                    y="-27"
                    width="68"
                    height="24"
                    rx="6"
                    fill={freeColor}
                    fillOpacity={0.12}
                    stroke={freeColor}
                    strokeWidth="1.4"
                    strokeDasharray="4 4"
                    className="free-slot"
                  />
                  <path d="M36 -19.5 V-10.5 M31.5 -15 H40.5" stroke={freeColor} strokeWidth="1.6" strokeLinecap="round" />
                </motion.g>
              )}
            </AnimatePresence>
          </g>
        )
      })}
    </svg>
  )
}

/** Compact two-row deck for lists: filled = taken, blue outline = free. */
export function MiniDeck({ capacity = 8, free, tone = "paper", className }: { capacity?: number; free: number; tone?: "paper" | "ink"; className?: string }) {
  const taken = capacity - free
  const ink = tone === "ink"
  const cols = Math.ceil(capacity / 2)
  return (
    <span
      className={cn("inline-grid gap-[3px]", className)}
      style={{ gridTemplateColumns: `repeat(${cols}, 10px)` }}
      role="img"
      aria-label={`${free} от ${capacity} места са свободни`}
    >
      {Array.from({ length: capacity }, (_, i) => {
        // top row = upper deck; fill order mirrors <Deck>: lower deck first, from the cab (right)
        const row = i < cols ? 1 : 0
        const col = i % cols
        const k = row === 0 ? cols - 1 - col : cols + (cols - 1 - col)
        const isTaken = k < taken
        return (
          <motion.span
            key={i}
            layout={false}
            animate={{ opacity: 1 }}
            className={cn(
              "h-[7px] rounded-[2px] transition-colors duration-500",
              isTaken
                ? ink
                  ? "bg-white/75"
                  : "bg-foreground/80"
                : ink
                  ? "border border-signal bg-signal/20"
                  : "border border-primary bg-primary/15",
            )}
          />
        )
      })}
    </span>
  )
}
