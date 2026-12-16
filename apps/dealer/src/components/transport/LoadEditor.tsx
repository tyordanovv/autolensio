import { useEffect, useId, useMemo, useRef, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { toast } from 'sonner';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { useCreateTransportLoad, useUpdateTransportLoad } from '@/hooks/useDashboard';
import {
  dateParts,
  daysBetween,
  formatDayRange,
  formatDayShort,
  isValidIsoDate,
  isWeekend,
  pickPickupDay,
  upcomingDays,
} from '@/lib/transportDates';
import {
  CITY_MAX_LENGTH,
  DESCRIPTION_MAX_LENGTH,
  FREQUENT_TRANSPORT_COUNTRIES,
  MAX_CAR_COUNT,
  PICKUP_STRIP_DAYS,
  TRANSPORT_COUNTRIES,
  carErrorKey,
  carTotal,
  citySuggestions,
  countryName,
  emptyLoadForm,
  loadTitle,
  loadToForm,
  newCarLine,
  toSaveLoadRequest,
  validateLoadForm,
  type CarLineForm,
  type LoadForm,
  type TransportLoad,
} from '@/lib/transportLoads';
import { cn } from '@/lib/utils';
import { CarLot } from './CarLot';
import { CountStepper } from './CountStepper';
import { RailNode } from './RouteLine';
import { Sheet, SheetBody, SheetFooter } from './Sheet';
import { usePickupTimingText } from './timing';

/*
 * The load editor, a panel over Превоз на коли like the carrier app's trip editor: the way drawn
 * as the rail it becomes on the card, the pickup days as a strip of tear-off days, then the cars,
 * one line per model with a stepper for how many, drawn as they are added. Errors show after the
 * first submit and then follow the typing.
 */

/** new: an empty form. edit: an open load. renew: an expired open load, same load, new days. copy: a new load from an old one. */
export type EditorMode = 'new' | 'edit' | 'renew' | 'copy';

function initialForm(mode: EditorMode, load?: TransportLoad): LoadForm {
  if (!load || mode === 'new') return emptyLoadForm();
  return loadToForm(load, mode === 'edit' ? 'edit' : 'copy');
}

function CountrySelect({ id, value, onChange }: { id: string; value: string; onChange: (code: string) => void }) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const { frequent, all } = useMemo(() => {
    const option = (code: string) => ({ code, name: countryName(code, lang) });
    return {
      frequent: FREQUENT_TRANSPORT_COUNTRIES.map(option),
      all: TRANSPORT_COUNTRIES.map(option).sort((a, b) => a.name.localeCompare(b.name, lang)),
    };
  }, [lang]);
  return (
    <span className="select-wrap">
      <select id={id} value={value} onChange={(event) => onChange(event.target.value)} className="input">
        <optgroup label={t('transport.frequent')}>
          {frequent.map((c) => (
            <option key={c.code} value={c.code}>
              {c.name}
            </option>
          ))}
        </optgroup>
        <optgroup label={t('transport.allCountries')}>
          {all.map((c) => (
            <option key={c.code} value={c.code}>
              {c.name}
            </option>
          ))}
        </optgroup>
      </select>
    </span>
  );
}

/**
 * The next three weeks, today first, weekends shaded. One tap picks a day; a later day then
 * becomes the last pickup day and the days between fill in; any other tap starts over.
 */
function DayStrip({
  from,
  to,
  today,
  onPick,
  labelledBy,
}: {
  from: string;
  to: string;
  today: string;
  onPick: (iso: string) => void;
  labelledBy: string;
}) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const ref = useRef<HTMLDivElement>(null);
  const days = useMemo(() => upcomingDays(today, PICKUP_STRIP_DAYS), [today]);

  useEffect(() => {
    // An edited load opens with its first day in view.
    ref.current?.querySelector('[aria-pressed="true"]')?.scrollIntoView({ block: 'nearest', inline: 'center' });
  }, []);

  return (
    <div
      ref={ref}
      role="group"
      aria-labelledby={labelledBy}
      className="-mx-5 flex gap-1.5 overflow-x-auto px-5 pb-2 pt-0.5 [scrollbar-width:thin] sm:-mx-6 sm:px-6"
    >
      {days.map((iso, i) => {
        const parts = dateParts(iso, lang);
        const chosen = iso === from || iso === to;
        const between = !!from && !!to && iso > from && iso < to;
        return (
          <button
            key={iso}
            type="button"
            aria-pressed={chosen}
            aria-label={formatDayShort(iso, lang)}
            onClick={() => onPick(iso)}
            className={cn('day-chip', isWeekend(iso) && 'is-weekend', between && 'is-between')}
          >
            <span className="text-[0.6875rem] leading-none">{i === 0 ? t('transport.today') : parts.weekday}</span>
            <span className="figure text-[1.25rem]">{parts.day}</span>
            <span className="text-[0.6875rem] leading-none">{parts.month}</span>
          </button>
        );
      })}
    </div>
  );
}

export function LoadEditor({
  mode,
  load,
  cities,
  today,
  onClose,
  onSaved,
}: {
  mode: EditorMode;
  /** The load edited, renewed or copied. */
  load?: TransportLoad;
  /** The dealer's earlier cities per country, offered first while typing. */
  cities: Map<string, string[]>;
  today: string;
  onClose: () => void;
  onSaved: (id: number) => void;
}) {
  const { t, i18n } = useTranslation();
  const lang = i18n.language;
  const ids = useId();
  const create = useCreateTransportLoad();
  const update = useUpdateTransportLoad();
  const saving = create.isPending || update.isPending;
  const updating = (mode === 'edit' || mode === 'renew') && load !== undefined;

  const [form, setForm] = useState<LoadForm>(() => initialForm(mode, load));
  const [submitted, setSubmitted] = useState(false);
  const [serverProblem, setServerProblem] = useState<string | null>(null);
  const fields = useRef(new Map<string, HTMLElement>());
  const [focusKey, setFocusKey] = useState<{ key: string; seq: number } | null>(null);

  const errors = validateLoadForm(form, today);
  const shown = submitted ? errors : {};
  const total = carTotal(form.cars);
  const timing = usePickupTimingText();

  useEffect(() => {
    if (focusKey) fields.current.get(focusKey.key)?.focus();
  }, [focusKey]);

  const register = (key: string) => (el: HTMLElement | null) => {
    if (el) fields.current.set(key, el);
    else fields.current.delete(key);
  };
  const patch = (change: Partial<LoadForm>) => setForm((f) => ({ ...f, ...change }));
  const patchCar = (key: string, change: Partial<CarLineForm>) =>
    setForm((f) => ({ ...f, cars: f.cars.map((car) => (car.key === key ? { ...car, ...change } : car)) }));

  const addCar = () => {
    const added = newCarLine();
    setForm((f) => ({ ...f, cars: [...f.cars, added] }));
    setFocusKey({ key: carErrorKey(added.key, 'description'), seq: Date.now() });
  };
  const removeCar = (index: number) => {
    const next = form.cars.filter((_, i) => i !== index);
    patch({ cars: next });
    // The button just vanished with its line: carry on at the line before, or the one after.
    const neighbour = next[Math.max(0, index - 1)];
    setFocusKey({ key: carErrorKey(neighbour.key, 'description'), seq: Date.now() });
  };

  /** `count` picks "колата" or "колите" in a car line's errors. */
  const error = (key: string, options?: { count: number }) => {
    const code = shown[key];
    if (!code) return undefined;
    return code === 'total' ? t('transport.errors.total', { max: MAX_CAR_COUNT }) : t(`transport.errors.${code}`, options);
  };

  const windowChosen = isValidIsoDate(form.pickupFrom) && isValidIsoDate(form.pickupTo) && form.pickupTo >= form.pickupFrom;
  const chosenText = windowChosen
    ? [
        form.pickupFrom === form.pickupTo
          ? formatDayShort(form.pickupFrom, lang)
          : `${formatDayShort(form.pickupFrom, lang)} – ${formatDayShort(form.pickupTo, lang)}`,
        t('transport.pickupDays', { count: daysBetween(form.pickupFrom, form.pickupTo) + 1 }),
        timing(form.pickupFrom, form.pickupTo, today),
      ]
        .filter(Boolean)
        .join(' · ')
    : undefined;

  const routeDone = form.fromCity.trim() !== '' && form.toCity.trim() !== '';
  const summaryParts = [
    routeDone ? loadTitle({ fromCity: form.fromCity.trim(), toCity: form.toCity.trim() }) : null,
    windowChosen ? formatDayRange(form.pickupFrom, form.pickupTo, lang) : null,
    t('transport.cars', { count: total }),
  ].filter(Boolean);

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    setSubmitted(true);
    setServerProblem(null);
    const firstError = Object.keys(errors)[0];
    if (firstError) {
      setFocusKey({ key: firstError, seq: Date.now() });
      return;
    }
    const data = toSaveLoadRequest(form);
    const handlers = {
      onSuccess: (saved: TransportLoad) => {
        toast.success(updating ? t('transport.updated') : t('transport.created'));
        onSaved(saved.id);
      },
      onError: (err: Error) => {
        if (isSessionExpiredError(err)) return;
        setServerProblem(err.message);
      },
    };
    if (updating && load) update.mutate({ id: load.id, data }, handlers);
    else create.mutate(data, handlers);
  };

  const sheetText = {
    new: { eyebrow: t('transport.eyebrow'), title: t('transport.newTitle') },
    edit: { eyebrow: load ? loadTitle(load) : '', title: t('transport.editTitle') },
    renew: { eyebrow: load ? loadTitle(load) : '', title: t('transport.renewTitle') },
    copy: { eyebrow: t('transport.copyEyebrow'), title: t('transport.newTitle') },
  }[mode];
  const intro = { new: t('transport.newIntro'), edit: null, renew: t('transport.renewIntro'), copy: t('transport.copyIntro') }[mode];
  const section = 'border-t border-border pt-6';

  const ends = [
    { end: 'from', role: 'origin', label: t('transport.from'), country: form.fromCountry, city: form.fromCity },
    { end: 'to', role: 'destination', label: t('transport.to'), country: form.toCountry, city: form.toCity },
  ] as const;

  return (
    <Sheet eyebrow={sheetText.eyebrow} title={sheetText.title} onClose={onClose}>
      <form noValidate onSubmit={onSubmit} className="flex min-h-0 flex-1 flex-col">
        <SheetBody>
          <div className="space-y-6">
            {intro && <p className="text-[0.9375rem] text-muted-foreground">{intro}</p>}

            <section aria-labelledby={`${ids}-route`}>
              <h3 id={`${ids}-route`} className="text-[1.25rem]">
                {t('transport.route')}
              </h3>
              <ol className="mt-4">
                {ends.map(({ end, role, label, country, city }) => {
                  const base = `${ids}-${end}`;
                  const cityKey = end === 'from' ? 'fromCity' : 'toCity';
                  const cityError = error(cityKey);
                  const suggestions = citySuggestions(country, lang, cities.get(country));
                  return (
                    <li key={end} className="grid grid-cols-[1.25rem_minmax(0,1fr)] gap-x-3">
                      <div aria-hidden="true" className="relative flex justify-center pt-1.5">
                        <RailNode role={role} lit={city.trim() !== ''} className="relative z-[1] h-3 w-3" />
                        {end === 'from' && (
                          <span className="absolute -bottom-1.5 top-5 w-[2px] overflow-hidden bg-border">
                            <span
                              className={cn(
                                'absolute inset-0 origin-top bg-primary transition-transform duration-[320ms] ease-out',
                                routeDone ? 'scale-y-100' : 'scale-y-0',
                              )}
                            />
                          </span>
                        )}
                      </div>
                      <div role="group" aria-labelledby={`${base}-label`} className={cn('min-w-0', end === 'from' && 'pb-6')}>
                        <p id={`${base}-label`} className="font-display text-[1.0625rem] font-semibold leading-tight">
                          {label}
                        </p>
                        <div className="mt-2 grid grid-cols-1 gap-2 sm:grid-cols-[minmax(0,12rem)_minmax(0,1fr)]">
                          <div>
                            <label htmlFor={`${base}-country`} className="sr-only">
                              {`${label}: ${t('transport.country')}`}
                            </label>
                            <CountrySelect
                              id={`${base}-country`}
                              value={country}
                              onChange={(code) => patch(end === 'from' ? { fromCountry: code } : { toCountry: code })}
                            />
                          </div>
                          <div>
                            <label htmlFor={`${base}-city`} className="sr-only">
                              {`${label}: ${t('transport.city')}`}
                            </label>
                            <input
                              id={`${base}-city`}
                              ref={register(cityKey)}
                              className="input"
                              value={city}
                              onChange={(event) =>
                                patch(end === 'from' ? { fromCity: event.target.value } : { toCity: event.target.value })
                              }
                              placeholder={t(end === 'from' ? 'transport.cityPlaceholderFrom' : 'transport.cityPlaceholderTo')}
                              maxLength={CITY_MAX_LENGTH}
                              autoComplete="off"
                              autoCapitalize="words"
                              enterKeyHint="next"
                              list={suggestions.length > 0 ? `${base}-cities` : undefined}
                              aria-invalid={cityError ? true : undefined}
                              aria-describedby={cityError ? `${base}-city-error` : undefined}
                            />
                            {suggestions.length > 0 && (
                              <datalist id={`${base}-cities`}>
                                {suggestions.map((name) => (
                                  <option key={name} value={name} />
                                ))}
                              </datalist>
                            )}
                          </div>
                        </div>
                        {cityError && (
                          <p id={`${base}-city-error`} className="field-error">
                            {cityError}
                          </p>
                        )}
                      </div>
                    </li>
                  );
                })}
              </ol>
              <div className="mt-3 pl-8">
                <button
                  type="button"
                  className="btn-quiet"
                  onClick={() =>
                    patch({ fromCountry: form.toCountry, fromCity: form.toCity, toCountry: form.fromCountry, toCity: form.fromCity })
                  }
                >
                  {t('transport.swap')}
                </button>
              </div>
            </section>

            <section aria-labelledby={`${ids}-pickup`} className={section}>
              <h3 id={`${ids}-pickup`} className="text-[1.25rem]">
                {t('transport.pickupTitle')}
              </h3>
              <p className="field-hint mb-3 mt-1">{t('transport.pickupHint')}</p>
              <DayStrip
                from={form.pickupFrom}
                to={form.pickupTo}
                today={today}
                labelledBy={`${ids}-pickup`}
                onPick={(day) => {
                  const next = pickPickupDay({ from: form.pickupFrom, to: form.pickupTo }, day);
                  patch({ pickupFrom: next.from, pickupTo: next.to });
                }}
              />
              <div className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-2">
                <span className="text-[0.9375rem] text-muted-foreground">{t('transport.otherDates')}</span>
                {/* Phones: the two days share the row; native date inputs keep a minimum width of their own. */}
                <span className="grid w-full grid-cols-[minmax(0,1fr)_auto_minmax(0,1fr)] items-center gap-2 sm:flex sm:w-auto">
                  <label htmlFor={`${ids}-pickup-from`} className="sr-only">
                    {t('transport.pickupFrom')}
                  </label>
                  <input
                    id={`${ids}-pickup-from`}
                    ref={register('pickup')}
                    type="date"
                    min={today}
                    value={form.pickupFrom}
                    onChange={(event) => {
                      const from = event.target.value;
                      patch({ pickupFrom: from, pickupTo: from && (!form.pickupTo || form.pickupTo < from) ? from : form.pickupTo });
                    }}
                    aria-invalid={shown.pickup ? true : undefined}
                    aria-describedby={shown.pickup ? `${ids}-pickup-error` : undefined}
                    className="input h-11 w-full min-w-0 sm:w-[10.5rem]"
                  />
                  <span aria-hidden="true" className="text-muted-foreground">
                    –
                  </span>
                  <label htmlFor={`${ids}-pickup-to`} className="sr-only">
                    {t('transport.pickupTo')}
                  </label>
                  <input
                    id={`${ids}-pickup-to`}
                    type="date"
                    min={form.pickupFrom || today}
                    value={form.pickupTo}
                    onChange={(event) => patch({ pickupTo: event.target.value })}
                    aria-invalid={shown.pickup ? true : undefined}
                    aria-describedby={shown.pickup ? `${ids}-pickup-error` : undefined}
                    className="input h-11 w-full min-w-0 sm:w-[10.5rem]"
                  />
                </span>
              </div>
              {shown.pickup && (
                <p id={`${ids}-pickup-error`} className="field-error">
                  {error('pickup')}
                </p>
              )}
              {chosenText && !shown.pickup && <p className="field-hint">{chosenText}</p>}
            </section>

            <section aria-labelledby={`${ids}-cars`} className={section}>
              <div className="flex items-end justify-between gap-4">
                <div className="min-w-0">
                  <h3 id={`${ids}-cars`} className="text-[1.25rem]">
                    {t('transport.carsTitle')}
                  </h3>
                  <p className="field-hint mt-0.5">{t('transport.carsHint')}</p>
                </div>
                <p className="shrink-0 whitespace-nowrap text-right">
                  <span className="figure text-[1.75rem]">{total}</span>{' '}
                  <span className="text-sm text-muted-foreground">{t('transport.ofMax', { max: MAX_CAR_COUNT })}</span>
                </p>
              </div>
              <div className="mt-4 rounded-[var(--radius-control)] bg-muted px-4 py-4">
                <CarLot lines={form.cars} animate size="md" />
              </div>
              <ol className="mt-4 space-y-3">
                {form.cars.map((car, index) => {
                  const base = `${ids}-${car.key}`;
                  const descriptionKey = carErrorKey(car.key, 'description');
                  const yearKey = carErrorKey(car.key, 'year');
                  const drivableKey = carErrorKey(car.key, 'drivable');
                  const descriptionError = error(descriptionKey);
                  const yearError = error(yearKey);
                  const drivableError = error(drivableKey, { count: car.count });
                  const name = car.description.trim() || t('transport.lineLabel', { n: index + 1 });
                  return (
                    <li
                      key={car.key}
                      role="group"
                      aria-label={t('transport.lineLabel', { n: index + 1 })}
                      className="rounded-[var(--radius-control)] border border-border p-3 sm:p-4"
                    >
                      <div className="grid grid-cols-[minmax(0,1fr)_6rem] gap-x-2.5">
                        <div className="min-w-0">
                          <label htmlFor={`${base}-description`} className="field-label">
                            {t('transport.model')}
                          </label>
                          <input
                            id={`${base}-description`}
                            ref={register(descriptionKey)}
                            className="input"
                            value={car.description}
                            onChange={(event) => patchCar(car.key, { description: event.target.value })}
                            placeholder={t('transport.modelPlaceholder')}
                            maxLength={DESCRIPTION_MAX_LENGTH}
                            autoComplete="off"
                            enterKeyHint="next"
                            aria-invalid={descriptionError ? true : undefined}
                            aria-describedby={descriptionError ? `${base}-description-error` : undefined}
                          />
                        </div>
                        <div>
                          <label htmlFor={`${base}-year`} className="field-label">
                            {t('transport.year')}
                          </label>
                          <input
                            id={`${base}-year`}
                            ref={register(yearKey)}
                            className="input"
                            value={car.year}
                            onChange={(event) => patchCar(car.key, { year: event.target.value.replace(/\D/g, '').slice(0, 4) })}
                            placeholder={t('transport.optionalShort')}
                            inputMode="numeric"
                            autoComplete="off"
                            aria-invalid={yearError ? true : undefined}
                            aria-describedby={yearError ? `${base}-year-error` : undefined}
                          />
                        </div>
                      </div>
                      {descriptionError && (
                        <p id={`${base}-description-error`} className="field-error">
                          {descriptionError}
                        </p>
                      )}
                      {yearError && (
                        <p id={`${base}-year-error`} className="field-error">
                          {yearError}
                        </p>
                      )}
                      {/* Nothing is chosen for the dealer: a car that doesn't run has to be winched on, and the carrier must know. */}
                      <div className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-2">
                        <span aria-hidden="true" className="text-[0.9375rem] text-muted-foreground">
                          {t('transport.drivableQuestion', { count: car.count })}
                        </span>
                        <div
                          role="radiogroup"
                          aria-label={t('transport.drivableOf', { car: name, count: car.count })}
                          aria-invalid={drivableError ? true : undefined}
                          aria-describedby={drivableError ? `${base}-drivable-error` : undefined}
                          className="segmented"
                        >
                          {([true, false] as const).map((value) => (
                            <label key={String(value)} className="min-w-[3.75rem]">
                              <input
                                ref={value ? register(drivableKey) : undefined}
                                type="radio"
                                name={`${base}-drivable`}
                                value={value ? 'yes' : 'no'}
                                className="sr-only"
                                checked={car.drivable === value}
                                onChange={() => patchCar(car.key, { drivable: value })}
                              />
                              {value ? t('common.yes') : t('common.no')}
                            </label>
                          ))}
                        </div>
                      </div>
                      {drivableError && (
                        <p id={`${base}-drivable-error`} className="field-error">
                          {drivableError}
                        </p>
                      )}
                      <div className="mt-3 flex items-center justify-between gap-3">
                        <div className="flex items-center gap-3">
                          <span aria-hidden="true" className="text-[0.9375rem] text-muted-foreground">
                            {t('transport.count')}
                          </span>
                          <CountStepper
                            value={car.count}
                            onChange={(count) => patchCar(car.key, { count })}
                            max={car.count + Math.max(0, MAX_CAR_COUNT - total)}
                            label={t('transport.countOf', { car: name })}
                            decreaseLabel={t('transport.countDecrease', { car: name })}
                            increaseLabel={t('transport.countIncrease', { car: name })}
                          />
                        </div>
                        {form.cars.length > 1 && (
                          <button
                            type="button"
                            className="btn-quiet is-danger"
                            onClick={() => removeCar(index)}
                            aria-label={t('transport.removeCarLabel', { car: name })}
                          >
                            {t('transport.removeCar')}
                          </button>
                        )}
                      </div>
                    </li>
                  );
                })}
              </ol>
              <div className="mt-3 flex flex-wrap items-center justify-between gap-x-4 gap-y-1">
                <button
                  type="button"
                  ref={register('cars')}
                  className="btn-quiet"
                  onClick={addCar}
                  disabled={total >= MAX_CAR_COUNT}
                >
                  {t('transport.addCar')}
                </button>
                {total >= MAX_CAR_COUNT && <p className="text-sm text-muted-foreground">{t('transport.maxReached', { max: MAX_CAR_COUNT })}</p>}
              </div>
              {shown.cars && <p className="field-error">{error('cars')}</p>}
            </section>

            <section className={section}>
              <label htmlFor={`${ids}-price`} className="field-label">
                {t('transport.price')}{' '}
                <span className="font-sans text-sm font-normal text-muted-foreground">{t('transport.optional')}</span>
              </label>
              <span className="relative block w-[10rem]">
                <input
                  id={`${ids}-price`}
                  ref={register('pricePerCar')}
                  className="input pr-10"
                  value={form.pricePerCar}
                  onChange={(event) => patch({ pricePerCar: event.target.value })}
                  inputMode="decimal"
                  autoComplete="off"
                  aria-invalid={shown.pricePerCar ? true : undefined}
                  aria-describedby={`${ids}-price-hint${shown.pricePerCar ? ` ${ids}-price-error` : ''}`}
                />
                <span aria-hidden="true" className="pointer-events-none absolute right-4 top-1/2 -translate-y-1/2 text-muted-foreground">
                  €
                </span>
              </span>
              {shown.pricePerCar && (
                <p id={`${ids}-price-error`} className="field-error">
                  {error('pricePerCar')}
                </p>
              )}
              <p id={`${ids}-price-hint`} className="field-hint">
                {t('transport.priceHint')}
              </p>
            </section>

            <p className={cn(section, 'text-sm leading-relaxed text-muted-foreground')}>{t('transport.privacyNote')}</p>
          </div>
        </SheetBody>

        <SheetFooter>
          {serverProblem && (
            <div role="alert" className="w-full rounded-[var(--radius-control)] border border-destructive/40 bg-destructive/5 px-3.5 py-2.5">
              <p className="text-sm font-semibold text-destructive">{t(updating ? 'transport.updateFailed' : 'transport.createFailed')}</p>
              <p className="mt-0.5 break-words text-sm text-muted-foreground">{serverProblem}</p>
            </div>
          )}
          <p className="min-w-0 flex-1 truncate text-sm text-muted-foreground">{summaryParts.join(' · ')}</p>
          <button type="submit" className="btn btn-primary w-full sm:w-auto" disabled={saving} aria-busy={saving || undefined}>
            {saving && <span className="spinner h-4 w-4" aria-hidden="true" />}
            {saving
              ? t(updating ? 'transport.saving' : 'transport.publishing')
              : updating
                ? t('transport.save')
                : t('transport.publish', { count: total })}
          </button>
        </SheetFooter>
      </form>
    </Sheet>
  );
}
