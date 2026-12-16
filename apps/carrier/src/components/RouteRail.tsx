import { cn } from "@/lib/cn";
import { countryName } from "@/lib/countries";
import { useI18n } from "@/lib/i18n";
import { nodeRole, type NodeRole, type RailStop } from "@/lib/route";

/*
 * The route, drawn as a line of stations: the origin a hollow ink ring, stops along the way small
 * grey dots, the destination solid signal blue. Cards draw it across (RouteLine); the editor draws
 * the same nodes down the form, lighting each one as its stop is filled in.
 */

/** One node. `lit` is false while an editor stop is still incomplete. */
export function RailNode({ role, lit = true, className }: { role: NodeRole; lit?: boolean; className?: string }) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        "block h-2.5 w-2.5 shrink-0 rounded-full border-2 transition-colors duration-normal ease-out",
        !lit && "border-input bg-card",
        lit && role === "origin" && "border-foreground bg-card",
        lit && role === "transit" && "border-muted-foreground bg-muted-foreground",
        lit && role === "destination" && "border-primary bg-primary",
        className,
      )}
    />
  );
}

/**
 * The route across a card: nodes evenly spaced on one blue line, the end cities named in full with
 * their country, the stops between in grey (on phones only the screen reader hears those). The end
 * cells are half as wide as the others, so every node sits at an even step along the line.
 */
export function RouteLine({ stops, className }: { stops: readonly RailStop[]; className?: string }) {
  const { lang } = useI18n();
  return (
    <ol className={cn("relative flex items-start", className)}>
      <span aria-hidden="true" className="absolute left-[5px] right-[5px] top-1 h-[2px] rounded-full bg-primary/45" />
      {stops.map((stop, i) => {
        const role = nodeRole(i, stops.length);
        const first = i === 0;
        const last = i === stops.length - 1;
        return (
          <li
            key={i}
            className={cn(
              "relative flex min-w-0 flex-col gap-1.5",
              first || last ? "flex-[0.5]" : "flex-1 items-center text-center",
              last && "items-end text-right",
            )}
          >
            <RailNode role={role} />
            {role === "transit" ? (
              <span className="sr-only max-w-full truncate text-[0.8125rem] leading-tight text-muted-foreground sm:not-sr-only">
                {stop.city}
              </span>
            ) : (
              <span className="whitespace-nowrap text-[0.875rem] font-semibold leading-tight">
                {stop.city}{" "}
                <abbr
                  title={countryName(stop.countryCode, lang)}
                  className="font-display text-[0.75rem] font-semibold text-muted-foreground no-underline"
                >
                  {stop.countryCode}
                </abbr>
              </span>
            )}
          </li>
        );
      })}
    </ol>
  );
}
