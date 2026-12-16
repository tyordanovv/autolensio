import { useI18n } from "@/lib/i18n";
import { cn } from "@/lib/cn";

const RING = "M8 32a22 22 0 1 1 44 0a22 22 0 1 1-44 0ZM17 32a13 13 0 1 0 26 0a13 13 0 1 0-26 0Z";

/**
 * The Autolensio mark, the same drawing as the dealer app's (apps/dealer/src/components/brand):
 * a lowercase "a" as a lens ring, a stem and an iris. Ring and stem take the text colour, the
 * iris the signal blue, so it works on paper and on the ink band alike.
 */
export function LogoMark({ className, irisClassName = "fill-primary" }: { className?: string; irisClassName?: string }) {
  return (
    <svg viewBox="0 0 64 64" className={className} focusable="false" aria-hidden="true">
      <path fill="currentColor" d={RING} />
      <rect fill="currentColor" x="47" y="10" width="9" height="44" rx="2" />
      <circle className={irisClassName} cx="30" cy="32" r="5.5" />
    </svg>
  );
}

/** The wordmark: always lowercase Manrope ExtraBold, loaded in index.html as a ten-letter subset. */
export function Wordmark({ className }: { className?: string }) {
  return (
    <span
      className={cn("font-extrabold leading-none tracking-[-0.03em]", className)}
      style={{ fontFamily: "Manrope, var(--font-sans)" }}
    >
      autolensio
    </span>
  );
}

/**
 * Mark, wordmark and the product name. On narrow phones the wordmark steps aside and the mark
 * carries the brand, so "Превозвачи" (which app this is) always fits.
 */
export function Logo({ onInk = false, className }: { onInk?: boolean; className?: string }) {
  const { t } = useI18n();
  return (
    <span className={cn("inline-flex items-center gap-2.5", className)}>
      <LogoMark className="h-7 w-7 shrink-0" irisClassName={onInk ? "fill-band-signal" : "fill-primary"} />
      <Wordmark className="hidden text-[1.3125rem] sm:inline" />
      <span
        aria-hidden="true"
        className={cn("hidden h-5 w-px sm:block", onInk ? "bg-band-foreground/25" : "bg-border")}
      />
      <span
        className={cn(
          "font-display text-[1.0625rem] font-semibold leading-none",
          onInk ? "text-band-muted" : "text-muted-foreground",
        )}
      >
        {t.brand.product}
      </span>
    </span>
  );
}
