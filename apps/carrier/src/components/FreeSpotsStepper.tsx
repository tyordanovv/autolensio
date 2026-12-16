import { useEffect, useRef } from "react";
import { AnimatePresence, m } from "motion/react";
import { cn } from "@/lib/cn";
import { useI18n } from "@/lib/i18n";
import { MAX_FREE_SPOTS } from "@/lib/config";

/*
 * Minus, the number, plus. The number rolls in the direction it moved (up for more, down for
 * fewer) in under 200ms; with reduced motion MotionConfig keeps only the fade. The buttons are
 * 44px squares (48px on the trip card's panel, as in the demo): this gets used one-handed, often
 * at a loading ramp. The editor uses the same control for the transporter's size.
 */

const ROLL = {
  enter: (direction: number) => ({ y: direction > 0 ? "55%" : "-55%", opacity: 0 }),
  center: { y: "0%", opacity: 1 },
  exit: (direction: number) => ({ y: direction > 0 ? "-55%" : "55%", opacity: 0 }),
};

interface StepperProps {
  value: number;
  onChange: (next: number) => void;
  /** Names the group for screen readers, e.g. "Свободни места". */
  label: string;
  /** Points the group at a visible label or hint. */
  describedBy?: string;
  min?: number;
  max?: number;
  /** "lg" on the trip card's panel. */
  size?: "md" | "lg";
  /** The buttons' names; "Едно място по-малко" / "Едно място повече" by default. */
  decreaseLabel?: string;
  increaseLabel?: string;
  className?: string;
}

export function FreeSpotsStepper({
  value,
  onChange,
  label,
  describedBy,
  min = 0,
  max = MAX_FREE_SPOTS,
  size = "md",
  decreaseLabel,
  increaseLabel,
  className,
}: StepperProps) {
  const { t } = useI18n();
  const previous = useRef(value);
  const direction = value >= previous.current ? 1 : -1;
  useEffect(() => {
    previous.current = value;
  }, [value]);

  return (
    <div role="group" aria-label={label} aria-describedby={describedBy} className={cn("flex items-center gap-1", className)}>
      <button
        type="button"
        className={cn("stepper-btn", size === "lg" && "stepper-btn-lg")}
        onClick={() => onChange(value - 1)}
        disabled={value <= min}
        aria-label={decreaseLabel ?? t.trips.spotsDecrease}
      >
        <span className="glyph-minus" aria-hidden="true" />
      </button>
      <output
        aria-live="polite"
        aria-atomic="true"
        className={cn(
          "figure relative block overflow-hidden text-center",
          size === "lg" ? "h-12 w-14 text-[2.125rem]" : "h-10 w-12 text-[1.75rem]",
        )}
      >
        <AnimatePresence initial={false} custom={direction}>
          <m.span
            key={value}
            custom={direction}
            variants={ROLL}
            initial="enter"
            animate="center"
            exit="exit"
            transition={{ duration: 0.18, ease: [0.22, 1, 0.36, 1] }}
            className="absolute inset-0 flex items-center justify-center"
          >
            {value}
          </m.span>
        </AnimatePresence>
      </output>
      <button
        type="button"
        className={cn("stepper-btn", size === "lg" && "stepper-btn-lg")}
        // Values above the cap (set elsewhere) can still go down, never further up.
        onClick={() => onChange(value + 1)}
        disabled={value >= max}
        aria-label={increaseLabel ?? t.trips.spotsIncrease}
      >
        <span className="glyph-plus" aria-hidden="true" />
      </button>
    </div>
  );
}
