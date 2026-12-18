import { cn } from '@/lib/utils';
import { CAR_BODY, CAR_WINDOW } from './CarLot';

/*
 * A carrier's transporter, side on, drawn as the carrier app draws it (apps/carrier/src/components/
 * Truck.tsx): two decks behind the cab, a car in every taken bay and a dashed blue bay with a plus
 * in every free one, as many bays as the transporter holds, half on each deck (an odd one below,
 * as on real transporters). Free bays come first, from the top deck's rear. Still here: in the
 * carrier app it moves because the carrier loads and unloads; a dealer only reads it.
 */

/** Half the bays on each deck; an odd one goes to the lower deck. Same rule as the carrier app's bayLayout. */
function bayLayout(capacity: number): { top: number; bottom: number; perDeck: number } {
  const total = Math.max(1, Math.round(capacity));
  const top = Math.floor(total / 2);
  const bottom = total - top;
  return { top, bottom, perDeck: Math.max(top, bottom) };
}

const FLOOR_X = 14;
const DECK_W = 312;
/** Room one car takes at full size: 68 wide plus a gap. */
const BAY_PITCH = 78;
const TOP_DECK_Y = 66;
const BOTTOM_DECK_Y = 114;

function Car() {
  return (
    <g>
      <path className="fill-foreground/[0.86]" d={CAR_BODY} />
      <path className="fill-card/75" d={CAR_WINDOW} />
      <circle className="fill-foreground/[0.86] stroke-card" strokeWidth="1.5" cx="17" cy="-4" r="5" />
      <circle className="fill-foreground/[0.86] stroke-card" strokeWidth="1.5" cx="54" cy="-4" r="5" />
    </g>
  );
}

function FreeBay() {
  return (
    <g>
      <rect
        className="fill-primary/[0.12] stroke-primary"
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

export function Transporter({ free, capacity, className }: { free: number; capacity: number; className?: string }) {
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
    <svg viewBox="0 0 400 150" className={cn('block h-auto w-full', className)} aria-hidden="true" focusable="false">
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
        <g key={i} transform={`translate(${bay.x.toFixed(1)} ${bay.y}) scale(${scale.toFixed(3)})`}>
          {i < free ? <FreeBay /> : <Car />}
        </g>
      ))}
    </svg>
  );
}
