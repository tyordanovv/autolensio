import { useEffect, useRef, useState } from 'react';
import { cn } from '@/lib/utils';

/*
 * A load's cars, drawn side on like the cars on the carrier app's transporter: one silhouette per
 * car, a wider gap between the lines, so "2 × Golf and a BMW" reads at a glance. In the editor a
 * car added drives in from the left (`.car-in`, a plain fade with reduced motion); the cars
 * already there when it opened just sit.
 */

/** The car's outline and window, also drawn on the transporter (Transporter.tsx). */
export const CAR_BODY =
  'M3 -6 Q3 -12 9 -13 L20 -14.5 Q27 -24 37 -25 L44 -25 Q53 -25 59 -16 L63 -15 Q67 -14 67.5 -10 L68 -6 Q68 -4 66 -4 L5 -4 Q3 -4 3 -6 Z';
export const CAR_WINDOW = 'M23.5 -15 Q29 -22.5 37 -23 L43 -23 Q50 -23 55 -16 Z';

export function CarShape({ className }: { className?: string }) {
  return (
    <svg viewBox="1 -27 69 29" className={cn('block h-auto', className)} aria-hidden="true" focusable="false">
      <path className="fill-foreground/[0.86]" d={CAR_BODY} />
      <path className="fill-card/75" d={CAR_WINDOW} />
      <circle className="fill-foreground/[0.86] stroke-card" strokeWidth="1.5" cx="17" cy="-4" r="5" />
      <circle className="fill-foreground/[0.86] stroke-card" strokeWidth="1.5" cx="54" cy="-4" r="5" />
    </svg>
  );
}

const CAR_WIDTH = { sm: 'w-10', md: 'w-12', lg: 'w-[3.75rem]' } as const;

/** Decides once, when it mounts, whether it drives in: re-renders never restart the animation. */
function LotCar({ enter, first, size }: { enter: boolean; first: boolean; size: keyof typeof CAR_WIDTH }) {
  const [drives] = useState(enter);
  return (
    <CarShape
      className={cn(
        CAR_WIDTH[size],
        first && 'ml-3 first:ml-0',
        drives && 'car-in',
      )}
    />
  );
}

export function CarLot({
  lines,
  animate = false,
  size = 'sm',
  className,
}: {
  /** One entry per car line, in order: its stable key and how many cars. */
  lines: readonly { key: string; count: number }[];
  /** In the editor: cars added after it opened drive in. */
  animate?: boolean;
  /** A few cars draw large; a full load draws small enough to fit the card's panel. */
  size?: keyof typeof CAR_WIDTH;
  className?: string;
}) {
  const ready = useRef(false);
  useEffect(() => {
    ready.current = true;
  }, []);

  return (
    <div aria-hidden="true" className={cn('flex flex-wrap items-end gap-x-1.5 gap-y-2.5', className)}>
      {lines.flatMap((line) =>
        Array.from({ length: line.count }, (_, i) => (
          <LotCar key={`${line.key}:${i}`} enter={animate && ready.current} first={i === 0} size={size} />
        )),
      )}
    </div>
  );
}
