import type { ReactNode } from 'react';
import { NavLink } from 'react-router-dom';
import { useTranslation } from 'react-i18next';

/**
 * The top of Превоз на коли: the section's title, its two pages as tabs (the dealer's own loads,
 * and the carriers' trips), then a line on what the open page is for. Both pages are routes, so a
 * tab is a link the address and Back follow.
 */
export function TransportHeader({ intro, action }: { intro: string; action?: ReactNode }) {
  const { t } = useTranslation();
  return (
    <header>
      <div className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4">
        <h1 className="page-title">{t('transport.eyebrow')}</h1>
        {action}
      </div>
      <nav aria-label={t('transport.sectionLabel')} className="page-tabs mt-5">
        <NavLink to="/transport" end>
          {t('transport.title')}
        </NavLink>
        <NavLink to="/transport/trips">{t('transport.trips.tab')}</NavLink>
      </nav>
      <p className="mt-4 max-w-[44rem] text-[0.9375rem] leading-relaxed text-muted-foreground">{intro}</p>
    </header>
  );
}
