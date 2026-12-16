import { useTranslation } from 'react-i18next';
import { countryName } from '@/lib/transportLoads';
import { cn } from '@/lib/utils';

/*
 * A load's way, drawn like the carrier app's route rail: the pickup a hollow ink ring, the
 * delivery solid signal blue, one blue line between. Cards draw it across (RouteLine); the editor
 * draws the same two nodes down the form, lighting each one once its city is filled in.
 */

export type NodeRole = 'origin' | 'destination';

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
        lit && role === 'destination' && 'border-primary bg-primary',
        className,
      )}
    />
  );
}

export function RouteLine({ from, to, className }: { from: RoutePoint; to: RoutePoint; className?: string }) {
  const { i18n } = useTranslation();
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
            {point.city}{' '}
            <abbr
              title={countryName(point.country, i18n.language)}
              className="font-display text-[0.75rem] font-semibold text-muted-foreground no-underline"
            >
              {point.country}
            </abbr>
          </span>
        </li>
      ))}
    </ol>
  );
}
