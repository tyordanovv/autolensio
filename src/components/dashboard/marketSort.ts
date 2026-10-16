import { Confidence, DashboardOverviewItem } from '@/types/dashboard';

export type MarketSort = 'activity' | 'fastest' | 'priceAsc' | 'priceDesc' | 'name';

export const MARKET_SORTS: MarketSort[] = ['activity', 'fastest', 'priceAsc', 'priceDesc', 'name'];

const CONFIDENCE_RANK: Record<Confidence, number> = { GREEN: 0, AMBER: 1, RED: 2 };

const byName = (a: DashboardOverviewItem, b: DashboardOverviewItem) =>
  a.make.localeCompare(b.make) ||
  a.model.localeCompare(b.model) ||
  a.computedGeneration.localeCompare(b.computedGeneration);

/** Missing values sort last whatever the direction — a model with no price isn't the cheapest. */
const nullsLast = (a: number | null, b: number | null, dir: 1 | -1) => {
  if (a == null && b == null) return 0;
  if (a == null) return 1;
  if (b == null) return -1;
  return (a - b) * dir;
};

export const sortMarket = (items: DashboardOverviewItem[], sort: MarketSort): DashboardOverviewItem[] => {
  const list = [...items];
  switch (sort) {
    // Most cars changing hands first: the models a dealer most likely stocks, and the ones
    // whose numbers rest on the most data. Alphabetical put Alfa Romeo at the top of the page.
    case 'activity':
      return list.sort(
        (a, b) =>
          b.stats.soldCount + b.stats.activeCount - (a.stats.soldCount + a.stats.activeCount) || byName(a, b),
      );
    // Fastest first, but within each confidence tier. Ranked purely by median days, the top
    // of the list was a handful of thinly-sampled outliers ("~4 days (3–70)").
    case 'fastest':
      return list.sort(
        (a, b) =>
          CONFIDENCE_RANK[a.stats.dtsConfidence] - CONFIDENCE_RANK[b.stats.dtsConfidence] ||
          nullsLast(a.stats.dtsMedian, b.stats.dtsMedian, 1) ||
          byName(a, b),
      );
    case 'priceAsc':
      return list.sort((a, b) => nullsLast(a.stats.priceMedian, b.stats.priceMedian, 1) || byName(a, b));
    case 'priceDesc':
      return list.sort((a, b) => nullsLast(a.stats.priceMedian, b.stats.priceMedian, -1) || byName(a, b));
    case 'name':
      return list.sort(byName);
  }
};

export const analyticsPath = (item: Pick<DashboardOverviewItem, 'make' | 'model' | 'computedGeneration'>) =>
  `/analytics/${encodeURIComponent(item.make)}/${encodeURIComponent(item.model)}/${encodeURIComponent(item.computedGeneration)}`;
