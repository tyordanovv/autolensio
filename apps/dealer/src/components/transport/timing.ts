import { useTranslation } from 'react-i18next';
import { pickupTiming } from '@/lib/transportDates';

/** "след 2 дни", "утре", "от днес", "още 3 дни", "последен ден днес": the words after a pickup window. */
export function usePickupTimingText() {
  const { t } = useTranslation();
  return (from: string, to: string, today: string): string => {
    const timing = pickupTiming(from, to, today);
    switch (timing.kind) {
      case 'in':
        return timing.days === 1 ? t('transport.tomorrow') : t('transport.inDays', { count: timing.days });
      case 'today':
        return t('transport.todayOnly');
      case 'fromToday':
        return t('transport.fromToday');
      case 'left':
        return t('transport.daysLeft', { count: timing.days });
      case 'lastDay':
        return t('transport.lastDay');
      case 'over':
        return '';
    }
  };
}
