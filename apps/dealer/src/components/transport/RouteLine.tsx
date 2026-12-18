import { useTranslation } from 'react-i18next';
import { countryName } from '@/lib/transportLoads';
import { cn } from '@/lib/utils';

/*
 * A way, drawn like the carrier app's route rail: the pickup a hollow ink ring, stops along the way
 * small grey dots, the delivery solid signal blue, one blue line through them. Cards draw it across
 * (RouteLine for a load's two ends, StopsLine for a carrier's trip and its stops); the editor draws
 * the same two nodes down the form, lighting each one once its city is filled in.
 */

export type NodeRole = 'origin' | 'transit' | 'destination';

export interface RoutePoint {
  country: string;
  city: string;
}

/** One node. `lit` is false while the editor's city is still empty. */
export function RailNode({ role, lit = true, className }: { role: NodeRole; lit?: boolean; className?: string }) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        'block h-2.5 w-2.5 shrink-0 rounded-full border-2 transition-colors duration-normal ease-out',
        !lit && 'border-input bg-card',
        lit && role === 'origin' && 'border-foreground bg-card',
        lit && role === 'transit' && 'border-muted-foreground bg-muted-foreground',
        lit && role === 'destination' && 'border-primary bg-primary',
        className,
      )}
    />
  );
}

const nodeRole = (index: number, count: number): NodeRole =>
  index === 0 ? 'origin' : index === count - 1 ? 'destination' : 'transit';

/** "Мюнхен DE": an end of the way, the country as its code with the name on hover. */
function EndName({ point }: { point: RoutePoint }) {
  const { i18n } = useTranslation();
  return (
    <>
      {point.city}{' '}
      <abbr
        title={countryName(point.country, i18n.language)}
        className="font-display text-[0.75rem] font-semibold text-muted-foreground no-underline"
      >
        {point.country}
      </abbr>
    </>
  );
}

export function RouteLine({ from, to, className }: { from: RoutePoint; to: RoutePoint; className?: string }) {
  const points: [RoutePoint, NodeRole][] = [
    [from, 'origin'],
    [to, 'destination'],
  ];
  return (
    <ol className={cn('relative flex items-start justify-between gap-6', className)}>
      <span aria-hidden="true" className="absolute left-[5px] right-[5px] top-1 h-[2px] rounded-full bg-primary/45" />
      {points.map(([point, role]) => (
        <li
          key={role}
          className={cn('relative flex min-w-0 flex-col gap-1.5', role === 'destination' && 'items-end text-right')}
        >
          <RailNode role={role} />
          <span className="max-w-full truncate text-[0.875rem] font-semibold leading-tight">
            <EndName point={point} />
          </span>
        </li>
      ))}
    </ol>
  );
}

/**
 * A trip's stops across a card: nodes evenly spaced on one blue line, the end cities named in full
 * with their country, the stops between in grey (on phones only the screen reader hears those).
 * The end cells are half as wide as the others, so every node sits at an even step along the line.
 */
export function StopsLine({ stops, className }: { stops: readonly RoutePoint[]; className?: string }) {
  const { i18n } = useTranslation();
  return (
    <ol className={cn('relative flex items-start', className)}>
      <span aria-hidden="true" className="absolute left-[5px] right-[5px] top-1 h-[2px] rounded-full bg-primary/45" />
      {stops.map((stop, i) => {
        const role = nodeRole(i, stops.length);
        const first = i === 0;
        const last = i === stops.length - 1;
        return (
          <li
            key={i}
            className={cn(
              'relative flex min-w-0 flex-col gap-1.5',
              first || last ? 'flex-[0.5]' : 'flex-1 items-center text-center',
              last && 'items-end text-right',
            )}
          >
            <RailNode role={role} />
            {role === 'transit' ? (
              <span
                title={countryName(stop.country, i18n.language)}
                className="sr-only max-w-full truncate text-[0.8125rem] leading-tight text-muted-foreground sm:not-sr-only"
              >
                {stop.city}
              </span>
            ) : (
              <span className="max-w-full truncate text-[0.875rem] font-semibold leading-tight">
                <EndName point={stop} />
              </span>
            )}
          </li>
        );
      })}
    </ol>
  );
}
