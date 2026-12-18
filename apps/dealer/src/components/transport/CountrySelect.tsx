import { useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { FREQUENT_TRANSPORT_COUNTRIES, TRANSPORT_COUNTRIES, countryName } from '@/lib/transportLoads';

/**
 * A native country select: the countries Bulgarian dealers use most first, then every country the
 * API accepts, by name. With `anyLabel` it starts with that choice, whose value is '' (the trip
 * search's "any country").
 */
export function CountrySelect({
  id,
  value,
  onChange,
  anyLabel,
}: {
  id: string;
  value: string;
  onChange: (code: string) => void;
  anyLabel?: string;
}) {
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
        {anyLabel !== undefined && <option value="">{anyLabel}</option>}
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
