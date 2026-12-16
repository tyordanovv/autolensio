import { forwardRef, useMemo, type SelectHTMLAttributes } from "react";
import { cn } from "@/lib/cn";
import { countryOptions } from "@/lib/countries";
import { useI18n } from "@/lib/i18n";

/**
 * The phone's own picker (a wheel on iOS, a sheet on Android) beats any custom dropdown here.
 * The common destinations come first in their own group; then every supported country A to Z.
 */
export const CountrySelect = forwardRef<HTMLSelectElement, SelectHTMLAttributes<HTMLSelectElement> & { value: string }>(
  function CountrySelect({ className, value, ...rest }, ref) {
    const { t, lang } = useI18n();
    const { frequent, all } = useMemo(() => countryOptions(lang), [lang]);
    return (
      <span className="select-wrap">
        <select ref={ref} value={value} className={cn("input", value === "" && "text-muted-foreground", className)} {...rest}>
          <option value="" disabled>
            {t.editor.chooseCountry}
          </option>
          <optgroup label={t.editor.frequent}>
            {frequent.map((c) => (
              <option key={c.code} value={c.code}>
                {c.name}
              </option>
            ))}
          </optgroup>
          <optgroup label={t.editor.allCountries}>
            {all.map((c) => (
              <option key={c.code} value={c.code}>
                {c.name}
              </option>
            ))}
          </optgroup>
        </select>
      </span>
    );
  },
);
