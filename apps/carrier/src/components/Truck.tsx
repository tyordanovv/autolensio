import { AnimatePresence, m, type Transition } from "motion/react";
import { bayLayout } from "@/lib/bays";
import { cn } from "@/lib/cn";

/*
 * The transporter, side on, drawn like the carrier demo: two decks behind the cab, a car in every
 * taken bay and a dashed blue bay with a plus in every free one. Free bays fill from the top deck's
 * rear. It draws as many bays as the trip's transporter holds (`capacity`), half on each deck.
 *
 * The change is the point, so it moves the way the demo does: a car loaded on drives in from the
 * left and settles, a car unloaded drives off to the right and fades, and the free bay that takes
 * its place pops in. Free bays breathe slowly (CSS, `.free-bay`). With reduced motion Motion keeps
 * only the fades and the breathing stops.
 */

const FLOOR_X = 14;
const DECK_W = 312;
/** Room one car takes at full size: 68 wide plus a gap. */
const BAY_PITCH = 78;
const TOP_DECK_Y = 66;
const BOTTOM_DECK_Y = 114;

const DRIVE: Transition = { type: "spring", duration: 0.45, bounce: 0.15 };
const FADE: Transition = { duration: 0.2, ease: [0.22, 1, 0.36, 1] };

function Car() {
  return (
    <g>
      <path
        className="fill-foreground/[0.86]"
        d="M3 -6 Q3 -12 9 -13 L20 -14.5 Q27 -24 37 -25 L44 -25 Q53 -25 59 -16 L63 -15 Q67 -14 67.5 -10 L68 -6 Q68 -4 66 -4 L5 -4 Q3 -4 3 -6 Z"
      />
      <path className="fill-card/75" d="M23.5 -15 Q29 -22.5 37 -23 L43 -23 Q50 -23 55 -16 Z" />
      <circle className="fill-foreground/[0.86] stroke-card" strokeWidth="1.5" cx="17" cy="-4" r="5" />
      <circle className="fill-foreground/[0.86] stroke-card" strokeWidth="1.5" cx="54" cy="-4" r="5" />
    </g>
  );
}

function FreeBay() {
  return (
    <g>
      <rect
        className="free-bay fill-primary/[0.12] stroke-primary"
        x="2"
        y="-27"
        width="68"
        height="24"
        rx="6"
        strokeWidth="1.4"
        strokeDasharray="4 4"
      />
      <path className="stroke-primary" strokeWidth="1.6" strokeLinecap="round" d="M36 -19.5 V-10.5 M31.5 -15 H40.5" />
    </g>
  );
}

const ORIGIN = { transformBox: "fill-box", transformOrigin: "50% 50%" } as const;

function Bay({ free, x, y, scale }: { free: boolean; x: number; y: number; scale: number }) {
  return (
    <g transform={`translate(${x.toFixed(1)} ${y}) scale(${scale.toFixed(3)})`}>
      <AnimatePresence initial={false}>
        {free ? (
          <m.g
            key="free"
            style={ORIGIN}
            initial={{ opacity: 0, scale: 0.85 }}
            animate={{ opacity: 1, scale: 1, transition: DRIVE }}
            exit={{ opacity: 0, scale: 0.85, transition: FADE }}
          >
            <FreeBay />
          </m.g>
        ) : (
          <m.g
            key="car"
            initial={{ opacity: 0, x: -30 }}
            animate={{ opacity: 1, x: 0, transition: { x: DRIVE, opacity: FADE } }}
            exit={{ opacity: 0, x: 30, transition: { x: DRIVE, opacity: { ...FADE, delay: 0.12 } } }}
          >
            <Car />
          </m.g>
        )}
      </AnimatePresence>
    </g>
  );
}

export function Truck({ free, capacity = 8, className }: { free: number; capacity?: number; className?: string }) {
  const { top, bottom, perDeck } = bayLayout(capacity);
  const pitch = DECK_W / perDeck;
  const scale = Math.min(1, pitch / BAY_PITCH);
  const inset = (pitch - BAY_PITCH * scale) / 2;
  // Bay i: the top deck left to right, then the bottom deck; the first `free` are free.
  const bays = [
    ...Array.from({ length: top }, (_, i) => ({ x: FLOOR_X + i * pitch + inset, y: TOP_DECK_Y })),
    ...Array.from({ length: bottom }, (_, i) => ({ x: FLOOR_X + i * pitch + inset, y: BOTTOM_DECK_Y })),
  ];
  const midPost = perDeck >= 2 ? FLOOR_X + Math.floor(perDeck / 2) * pitch - 5 : null;

  return (
    <svg viewBox="0 0 400 150" className={cn("block h-auto w-full", className)} aria-hidden="true" focusable="false">
      <line x1="0" x2="400" y1="140.5" y2="140.5" className="stroke-foreground/30" strokeDasharray="2 5" />
      {/* Decks, posts and the chassis. */}
      <g className="fill-foreground/30">
        <rect x="10" y="66" width="316" height="3" rx="1" />
        <rect x="10" y="114" width="316" height="4" rx="1" />
        <rect x="10" y="66" width="3" height="48" />
        {midPost !== null && <rect x={midPost} y="66" width="3" height="48" />}
        <rect x="323" y="66" width="3" height="48" />
        <rect x="30" y="118" width="300" height="5" rx="1.5" />
        <rect x="330" y="116" width="62" height="5" rx="1.5" />
      </g>
      {/* Cab. */}
      <path
        className="fill-foreground/[0.12] stroke-foreground/30"
        d="M330 120 V58 Q330 52 336 52 H366 Q371 52 374 56 L390 80 Q392 83 392 87 V120 Z"
      />
      <path className="fill-primary/[0.22]" d="M337 60 H364 Q367 60 369 63 L381 80 H337 Z" />
      {/* Wheels. */}
      {[62, 88, 262, 288, 366].map((cx) => (
        <g key={cx}>
          <circle className="fill-card stroke-foreground/30" strokeWidth="3" cx={cx} cy="130" r="10" />
          <circle className="fill-foreground/30" cx={cx} cy="130" r="2.5" />
        </g>
      ))}

      {bays.map((bay, i) => (
        <Bay key={i} free={i < free} x={bay.x} y={bay.y} scale={scale} />
      ))}
    </svg>
  );
}

/** The same bays as two rows of small squares: the sidebar's "next trip" at a glance. */
export function BayStrip({ free, capacity = 8, className }: { free: number; capacity?: number; className?: string }) {
  const { top, bottom } = bayLayout(capacity);
  const row = (count: number, offset: number) => (
    <span className="flex gap-[3px]">
      {Array.from({ length: count }, (_, i) => (
        <span
          key={i}
          className={cn(
            "block h-[7px] w-[10px] rounded-[2px]",
            offset + i < free ? "border border-dashed border-band-signal" : "bg-band-foreground/75",
          )}
        />
      ))}
    </span>
  );
  return (
    <span aria-hidden="true" className={cn("flex w-max flex-col gap-[3px]", className)}>
      {top > 0 && row(top, 0)}
      {row(bottom, top)}
    </span>
  );
}
