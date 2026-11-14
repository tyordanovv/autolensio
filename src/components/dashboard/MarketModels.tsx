import { useMemo, useState } from 'react';
import { LayoutGrid, Rows3, Search } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { DashboardOverviewItem, Confidence } from '@/types/dashboard';
import type { ModelSignal } from '@/types/market';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { ToggleGroup, ToggleGroupItem } from '@/components/ui/toggle-group';
import SoldPerformanceTable from './SoldPerformanceTable';
import MarketOverviewCards from './MarketOverviewCards';
import { ConfidenceGlyph } from './ConfidenceBars';
import { MARKET_SORTS, MarketSort, sortMarket } from './marketSort';

type View = 'table' | 'cards';

const VIEW_KEY = 'market-view';
const PAGE_SIZE: Record<View, number> = { table: 25, cards: 12 };

const SORT_LABEL: Record<MarketSort, string> = {
  activity: 'marketOverview.sortActivity',
  fastest: 'marketOverview.sortFastest',
  priceAsc: 'marketOverview.sortPriceAsc',
  priceDesc: 'marketOverview.sortPriceDesc',
  name: 'marketOverview.sortName',
};

const readView = (): View => {
  try {
    return localStorage.getItem(VIEW_KEY) === 'cards' ? 'cards' : 'table';
  } catch {
    return 'table';
  }
};

const LEGEND: { confidence: Confidence; key: string }[] = [
  { confidence: 'GREEN', key: 'analyticsDetail.confidenceHigh' },
  { confidence: 'AMBER', key: 'analyticsDetail.confidenceMedium' },
  { confidence: 'RED', key: 'analyticsDetail.confidenceLow' },
];

interface MarketModelsProps {
  data: DashboardOverviewItem[];
  isLoading: boolean;
  /** Model-level supply cover by `depthKey`; empty until the market-signal run loads. */
  depth?: Map<string, ModelSignal>;
}

/**
 * "Sold performance" and "Market by model" were two lists of the same models, each with its own
 * search box, its own sort order and its own "show more". One list now, with one search and one
 * sort, shown either as a dense table or as cards. That search is also the only one on the
 * overview: a second, catalog-wide box used to sit above the stats and do the same job.
 */
const MarketModels = ({ data, isLoading, depth }: MarketModelsProps) => {
  const { t } = useTranslation();
  const [search, setSearch] = useState('');
  const [sort, setSort] = useState<MarketSort>('activity');
  const [view, setView] = useState<View>(readView);
  const [visibleCount, setVisibleCount] = useState(PAGE_SIZE[view]);

  const changeView = (next: View) => {
    setView(next);
    setVisibleCount(PAGE_SIZE[next]);
    try {
      localStorage.setItem(VIEW_KEY, next);
    } catch {
      /* private mode — the choice just won't stick */
    }
  };

  const filtered = useMemo(() => {
    const words = search.toLowerCase().split(/\s+/).filter(Boolean);
    const matches = words.length === 0
      ? data
      : data.filter(item => {
          const haystack = `${item.make} ${item.model} ${item.computedGeneration}`.toLowerCase();
          return words.every(w => haystack.includes(w));
        });
    return sortMarket(matches, sort);
  }, [data, search, sort]);

  const priceScaleMax = useMemo(
    () => Math.max(...data.map(d => d.stats.priceP75).filter((p): p is number => p != null), 1),
    [data],
  );

  if (isLoading) {
    return (
      <div className="card-glass p-4 sm:p-6 space-y-4">
        <div className="flex items-center justify-between">
          <Skeleton className="h-8 w-48" />
          <Skeleton className="h-10 w-64" />
        </div>
        {[...Array(6)].map((_, i) => <Skeleton key={i} className="h-12 w-full" />)}
      </div>
    );
  }

  const visible = filtered.slice(0, visibleCount);
  const remaining = filtered.length - visible.length;

  return (
    <section className="card-glass p-4 sm:p-6 space-y-4">
      <div>
        <h2 className="text-lg sm:text-xl font-semibold text-foreground">{t('marketOverview.title')}</h2>
        <p className="text-sm text-muted-foreground">{t('marketOverview.subtitle')}</p>
      </div>

      <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
        <div data-tour="dashboard-search" className="relative flex-1">
          <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
          <Input
            type="search"
            placeholder={t('carSearch.placeholder')}
            aria-label={t('carSearch.placeholder')}
            value={search}
            onChange={e => {
              setSearch(e.target.value);
              setVisibleCount(PAGE_SIZE[view]);
            }}
            className="h-11 pl-10 text-base input-automotive"
          />
        </div>
        <div className="flex gap-2">
          <Select value={sort} onValueChange={v => setSort(v as MarketSort)}>
            <SelectTrigger className="h-11 w-full sm:w-48" aria-label={t('marketOverview.sortLabel')}>
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              {MARKET_SORTS.map(s => (
                <SelectItem key={s} value={s}>{t(SORT_LABEL[s])}</SelectItem>
              ))}
            </SelectContent>
          </Select>
          <ToggleGroup
            type="single"
            value={view}
            onValueChange={v => v && changeView(v as View)}
            variant="outline"
            className="justify-start [&>button]:h-11 [&>button]:w-11"
          >
            <ToggleGroupItem value="table" aria-label={t('marketOverview.viewTable')} title={t('marketOverview.viewTable')}>
              <Rows3 className="h-4 w-4" />
            </ToggleGroupItem>
            <ToggleGroupItem value="cards" aria-label={t('marketOverview.viewCards')} title={t('marketOverview.viewCards')}>
              <LayoutGrid className="h-4 w-4" />
            </ToggleGroupItem>
          </ToggleGroup>
        </div>
      </div>

      {/* The dots appear on every row; say once what they mean. */}
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
        <span>{t('marketOverview.confidenceLegend')}</span>
        {LEGEND.map(l => (
          <span key={l.confidence} className="flex items-center gap-1.5">
            <ConfidenceGlyph confidence={l.confidence} />
            {t(l.key)}
          </span>
        ))}
        <span className="hidden md:inline ml-auto">{t('marketOverview.rowHint')}</span>
      </div>

      {filtered.length === 0 ? (
        <div className="text-center py-8 text-muted-foreground">
          {t('soldPerformance.noResults')} "{search}"
        </div>
      ) : view === 'table' ? (
        <SoldPerformanceTable items={visible} sort={sort} onSortChange={setSort} depth={depth} />
      ) : (
        <MarketOverviewCards items={visible} priceScaleMax={priceScaleMax} depth={depth} />
      )}

      {remaining > 0 && (
        <div className="flex justify-center">
          <Button variant="outline" onClick={() => setVisibleCount(c => c + PAGE_SIZE[view])}>
            {t('soldPerformance.showMore')} ({remaining} {t('soldPerformance.remaining')})
          </Button>
        </div>
      )}
    </section>
  );
};

export default MarketModels;
