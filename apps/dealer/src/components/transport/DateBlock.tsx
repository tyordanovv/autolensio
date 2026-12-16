import { useTranslation } from 'react-i18next';
import { dateParts } from '@/lib/transportDates';
import { cn } from '@/lib/utils';

/** Weekday, day and month stacked, like a tear-off calendar: the column the eye runs down. */
export function DateBlock({ iso, muted = false }: { iso: string; muted?: boolean }) {
  const { i18n } = useTranslation();
  const { weekday, day, month } = dateParts(iso, i18n.language);
  return (
    <div aria-hidden="true" className={cn('w-10 shrink-0 text-center leading-none', muted && 'opacity-60')}>
      <span className="block text-[0.6875rem] text-muted-foreground">{weekday}</span>
      <span className="figure mt-1 block text-[1.625rem]">{day}</span>
      <span className="mt-1 block text-[0.6875rem] text-muted-foreground">{month}</span>
    </div>
  );
}
