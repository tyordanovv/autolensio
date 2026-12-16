import { cn } from '@/lib/utils';

/*
 * Minus, the number, plus: the carrier app's stepper, here for how many cars of a model. The
 * buttons are 44px squares; the number fades in from below as it changes (`.count-in`).
 */
export function CountStepper({
  value,
  onChange,
  label,
  decreaseLabel,
  increaseLabel,
  min = 1,
  max,
  className,
}: {
  value: number;
  onChange: (next: number) => void;
  /** Names the group for screen readers, e.g. "Брой: VW Golf 8". */
  label: string;
  decreaseLabel: string;
  increaseLabel: string;
  min?: number;
  max: number;
  className?: string;
}) {
  return (
    <div role="group" aria-label={label} className={cn('flex items-center gap-1', className)}>
      <button
        type="button"
        className="stepper-btn"
        onClick={() => onChange(value - 1)}
        disabled={value <= min}
        aria-label={decreaseLabel}
      >
        <span className="glyph-minus" aria-hidden="true" />
      </button>
      <output aria-live="polite" aria-atomic="true" className="figure block w-9 overflow-hidden text-center text-[1.5rem]">
        <span key={value} className="count-in inline-block">
          {value}
        </span>
      </output>
      <button
        type="button"
        className="stepper-btn"
        onClick={() => onChange(value + 1)}
        disabled={value >= max}
        aria-label={increaseLabel}
      >
        <span className="glyph-plus" aria-hidden="true" />
      </button>
    </div>
  );
}
