import { describe, expect, it } from 'vitest';
import { depthKey, formatCover, importsPerMonth, indexDepth, modelAnalyticsPath, seasonTip } from './marketSignals';
import type { ModelSignal, SeasonalFactor } from '@/types/market';
import type { DashboardOverviewItem } from '@/types/dashboard';

const calendar = (...f: number[]): SeasonalFactor[] => f.map((factor, i) => ({ month: i + 1, factor }));
const BG = calendar(0.97, 0.89, 0.97, 0.98, 0.99, 1.04, 1.17, 1.14, 0.95, 1.04, 0.96, 0.92);

describe('seasonTip', () => {
  it('flags the summer peak a month ahead', () => {
    expect(seasonTip(null, BG, new Date(2026, 5, 3))).toEqual({ kind: 'peak', month: 7, pct: 17 });
  });

  it('warns about a weak month ahead', () => {
    expect(seasonTip(null, BG, new Date(2026, 10, 3))).toEqual({ kind: 'dip', month: 12, pct: 8 });
  });

  it('wraps around the year end', () => {
    expect(seasonTip(null, BG, new Date(2026, 11, 3))).toEqual({ kind: 'dip', month: 2, pct: 11 });
  });

  it('says nothing for ordinary months or without a calendar', () => {
    expect(seasonTip(null, BG, new Date(2026, 2, 3))).toBeNull();
    expect(seasonTip(null, [], new Date(2026, 5, 3))).toBeNull();
  });
});

describe('depth helpers', () => {
  it('matches models case-insensitively', () => {
    const row = { make: 'toyota', model: 'Rav4' } as ModelSignal;
    expect(indexDepth([row]).get(depthKey('Toyota', 'RAV4'))).toBe(row);
  });

  it('formats cover and monthly imports', () => {
    expect(formatCover(3.6, 'bg')).toBe('3,6');
    expect(formatCover(3, 'en')).toBe('3.0');
    expect(importsPerMonth(2982)).toBe(249);
  });

  it('links a model card to its busiest generation', () => {
    const item = (generation: string, active: number): DashboardOverviewItem => ({
      make: 'kia', model: 'Sportage', computedGeneration: generation, inventoryTrap: false,
      stats: { activeCount: active, soldCount: 0 } as DashboardOverviewItem['stats'],
    });
    const overview = [item('III', 40), item('IV', 300), item('V', 120)];
    expect(modelAnalyticsPath('Kia', 'sportage', overview)).toBe('/analytics/kia/Sportage/IV');
    expect(modelAnalyticsPath('Kia', 'Niro', overview)).toBeNull();
  });
});
