import type { TFunction } from 'i18next';

/**
 * "Listings ask -13% more than buyers pay" said the opposite of what it meant. Pick the
 * sentence by the sign and always print the magnitude.
 */
export const askingGapText = (t: TFunction, pct: number) => {
  if (pct > 0) return t('stats.askingGapAbove', { pct });
  if (pct < 0) return t('stats.askingGapBelow', { pct: Math.abs(pct) });
  return t('stats.askingGapEqual');
};
