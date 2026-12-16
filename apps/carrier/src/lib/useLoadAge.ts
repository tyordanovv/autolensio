import { useI18n } from "./i18n";
import { daysSincePosted } from "./loadFilters";
import type { Load } from "./loads";

/** "днес", "вчера", "преди 3 дни": how long a load has waited. */
export function useLoadAge() {
  const { t } = useI18n();
  return (load: Load) => {
    const days = daysSincePosted(load);
    return days === 0 ? t.loads.ageToday : days === 1 ? t.loads.ageYesterday : t.loads.ageDays(days);
  };
}
