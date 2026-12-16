import { useEffect, useId, useRef, useState } from "react";
import { m } from "motion/react";
import { cn } from "@/lib/cn";
import { citySuggestions } from "@/lib/countries";
import { useI18n } from "@/lib/i18n";
import { CITY_MAX_LENGTH, isStopComplete, MAX_STOPS, stop, type StopDraft, type TripErrors } from "@/lib/tripDraft";
import { CountrySelect } from "./CountrySelect";
import { nodeRole } from "@/lib/route";
import { RailNode } from "./RouteRail";
import { QuietButton } from "./ui";

/*
 * The route, drawn as the rail it will become on the card: one row per stop on a vertical line.
 * As each stop gets its country and city its node lights, and the blue fill runs down to it, so
 * the form shows how far along it is without a progress bar. Transit stops go between the first
 * and the last; the direction flips for the way back.
 */

interface RouteEditorProps {
  stops: StopDraft[];
  onChange: (stops: StopDraft[]) => void;
  errors: TripErrors["stops"];
  /** Cities this carrier used before, per country code. */
  usedCities: Map<string, string[]>;
  /** Bumped by the editor after a failed submit: focus the first stop with an error. */
  focusRequest?: { key: string; seq: number } | null;
}

type FocusTarget = { key: string; field: "country" | "city" };

export function RouteEditor({ stops, onChange, errors, usedCities, focusRequest }: RouteEditorProps) {
  const { t, lang } = useI18n();
  const idPrefix = useId();
  const selects = useRef(new Map<string, HTMLSelectElement>());
  const cities = useRef(new Map<string, HTMLInputElement>());
  const [focusTarget, setFocusTarget] = useState<FocusTarget | null>(null);
  // Stops present when the editor opened appear as they are; added ones fade in.
  const initialKeys = useRef(new Set(stops.map((s) => s.key)));

  useEffect(() => {
    if (!focusTarget) return;
    const map = focusTarget.field === "country" ? selects.current : cities.current;
    map.get(focusTarget.key)?.focus();
  }, [focusTarget]);

  useEffect(() => {
    if (!focusRequest) return;
    const stopErrors = errors[focusRequest.key];
    setFocusTarget({ key: focusRequest.key, field: stopErrors?.country ? "country" : "city" });
    // Runs per request (seq), not on every keystroke that changes the errors.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [focusRequest]);

  const update = (key: string, patch: Partial<StopDraft>) =>
    onChange(stops.map((s) => (s.key === key ? { ...s, ...patch } : s)));

  const addStop = () => {
    const added = stop();
    onChange([...stops.slice(0, -1), added, stops[stops.length - 1]]);
    setFocusTarget({ key: added.key, field: "country" });
  };

  const removeStop = (index: number) => {
    const previous = stops[index - 1];
    onChange(stops.filter((_, i) => i !== index));
    // The button just vanished with its row: continue from the stop before it.
    setFocusTarget({ key: previous.key, field: "city" });
  };

  // The fill runs to the last stop of the unbroken run of complete stops from the top.
  let litCount = 0;
  while (litCount < stops.length && isStopComplete(stops[litCount])) litCount++;

  const labelFor = (i: number) => (i === 0 ? t.editor.from : i === stops.length - 1 ? t.editor.to : t.editor.stop(i));

  return (
    <div>
      <ol>
        {stops.map((s, i) => {
          const role = nodeRole(i, stops.length);
          const last = i === stops.length - 1;
          const stopErrors = errors[s.key] ?? {};
          const base = `${idPrefix}-${s.key}`;
          const label = labelFor(i);
          const suggestions = citySuggestions(s.countryCode, lang, usedCities.get(s.countryCode));

          return (
            <m.li
              key={s.key}
              initial={initialKeys.current.has(s.key) ? false : { opacity: 0, y: -6 }}
              animate={{ opacity: 1, y: 0 }}
              transition={{ duration: 0.2, ease: [0.22, 1, 0.36, 1] }}
              className="grid grid-cols-[1.25rem_minmax(0,1fr)] gap-x-3"
            >
              {/* Node level with the label; a segment down to the next stop's node, filling blue. */}
              <div aria-hidden="true" className="relative flex justify-center pt-2">
                <RailNode role={role} lit={i < litCount} className="relative z-[1] h-3 w-3" />
                {!last && (
                  <span className="absolute -bottom-2 top-5 w-[2px] overflow-hidden bg-border">
                    <span
                      className={cn(
                        "absolute inset-0 origin-top bg-primary transition-transform duration-[320ms] ease-out",
                        i + 1 < litCount ? "scale-y-100" : "scale-y-0",
                      )}
                    />
                  </span>
                )}
              </div>

              <div role="group" aria-labelledby={`${base}-label`} className={cn("min-w-0", !last && "pb-6")}>
                <div className="flex min-h-7 items-center justify-between gap-3">
                  <p id={`${base}-label`} className="font-display text-[1.0625rem] font-semibold leading-tight">
                    {label}
                  </p>
                  {role === "transit" && (
                    <QuietButton
                      danger
                      className="min-h-7 text-[0.9375rem]"
                      onClick={() => removeStop(i)}
                      aria-label={t.editor.removeStop(s.city.trim() || label)}
                    >
                      {t.editor.removeStopShort}
                    </QuietButton>
                  )}
                </div>
                <div className="mt-2 grid grid-cols-1 gap-2 sm:grid-cols-[minmax(0,12rem)_minmax(0,1fr)]">
                  <div>
                    <label htmlFor={`${base}-country`} className="sr-only">
                      {`${label}: ${t.editor.country}`}
                    </label>
                    <CountrySelect
                      id={`${base}-country`}
                      ref={(el) => {
                        if (el) selects.current.set(s.key, el);
                        else selects.current.delete(s.key);
                      }}
                      value={s.countryCode}
                      onChange={(event) => update(s.key, { countryCode: event.target.value })}
                      aria-invalid={stopErrors.country ? true : undefined}
                      aria-describedby={stopErrors.country ? `${base}-country-error` : undefined}
                    />
                  </div>
                  <div>
                    <label htmlFor={`${base}-city`} className="sr-only">
                      {`${label}: ${t.editor.city}`}
                    </label>
                    <input
                      id={`${base}-city`}
                      ref={(el) => {
                        if (el) cities.current.set(s.key, el);
                        else cities.current.delete(s.key);
                      }}
                      className="input"
                      value={s.city}
                      onChange={(event) => update(s.key, { city: event.target.value })}
                      placeholder={t.editor.city}
                      maxLength={CITY_MAX_LENGTH}
                      autoComplete="off"
                      autoCapitalize="words"
                      enterKeyHint="next"
                      list={suggestions.length > 0 ? `${base}-cities` : undefined}
                      aria-invalid={stopErrors.city ? true : undefined}
                      aria-describedby={stopErrors.city ? `${base}-city-error` : undefined}
                    />
                    {suggestions.length > 0 && (
                      <datalist id={`${base}-cities`}>
                        {suggestions.map((city) => (
                          <option key={city} value={city} />
                        ))}
                      </datalist>
                    )}
                  </div>
                </div>
                {stopErrors.country && (
                  <p id={`${base}-country-error`} className="field-error">
                    {t.editor[stopErrors.country]}
                  </p>
                )}
                {stopErrors.city && (
                  <p id={`${base}-city-error`} className="field-error">
                    {t.editor[stopErrors.city]}
                  </p>
                )}
              </div>
            </m.li>
          );
        })}
      </ol>

      <div className="mt-3 flex flex-wrap gap-x-6 gap-y-1 pl-8">
        {stops.length < MAX_STOPS && <QuietButton onClick={addStop}>{t.editor.addStop}</QuietButton>}
        <QuietButton onClick={() => onChange([...stops].reverse())}>{t.editor.reverse}</QuietButton>
      </div>
    </div>
  );
}
