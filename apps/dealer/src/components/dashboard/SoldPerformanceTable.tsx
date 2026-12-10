import { useNavigate } from 'react-router-dom';
import { DashboardOverviewItem } from '@/types/dashboard';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { ArrowDown, ArrowUp, ArrowUpDown, ChevronRight } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useTranslation } from 'react-i18next';
import ConfidenceBars from './ConfidenceBars';
import BrandLogo from './BrandLogo';
import { formatEur, formatMake, formatNumber } from '@/lib/format';
import { MarketSort, analyticsPath } from './marketSort';
import type { ModelSignal } from '@/types/market';
import SupplyCoverChip from '@/components/market/SupplyCoverChip';
import { depthKey } from '@/lib/marketSignals';

interface SoldPerformanceTableProps {
  items: DashboardOverviewItem[];
  sort: MarketSort;
  onSortChange: (sort: MarketSort) => void;
  depth?: Map<string, ModelSignal>;
}

/**
 * The table view of "Market by model". A row goes straight to the model's analytics — it used
 * to open a popup repeating four of the numbers below and ask for a second click.
 */
const SoldPerformanceTable = ({ items, sort, onSortChange, depth }: SoldPerformanceTableProps) => {
  const { t } = useTranslation();
  const navigate = useNavigate();

  // Every range bar shares one scale, so a longer, further-right band is a slower model.
  const daysScale = Math.max(...items.map(i => i.stats.dtsP75 ?? i.stats.dtsMedian ?? 0), 1);
  const onScale = (days: number) => Math.min(100, Math.max(0, (days / daysScale) * 100));

  const header = (label: string, active: boolean, onClick: () => void, icon?: React.ReactNode, align: 'left' | 'right' = 'left', width?: string) => (
    <TableHead className={[align === 'right' ? 'text-right' : '', width ?? ''].join(' ')}>
      <Button
        variant="ghost"
        size="sm"
        onClick={onClick}
        className={`font-medium -mx-3 text-xs sm:text-sm ${active ? 'text-foreground' : 'text-muted-foreground hover:text-foreground'}`}
      >
        {label}
        {icon ?? <ArrowUpDown className="ml-1.5 h-3.5 w-3.5 opacity-60" />}
      </Button>
    </TableHead>
  );

  const down = <ArrowDown className="ml-1.5 h-3.5 w-3.5" />;
  const up = <ArrowUp className="ml-1.5 h-3.5 w-3.5" />;

  return (
    <div className="rounded-lg border border-border overflow-x-auto">
      <Table className="min-w-[640px]">
        <TableHeader>
          <TableRow className="bg-secondary/50 hover:bg-secondary/50">
            {/* Fixed shares: the free width used to pile up between the model name and its price. */}
            {header(t('soldPerformance.vehicle'), sort === 'name', () => onSortChange('name'), sort === 'name' ? down : undefined, 'left', 'lg:w-[30%]')}
            {header(
              t('marketOverview.colPrice'),
              sort === 'priceAsc' || sort === 'priceDesc',
              () => onSortChange(sort === 'priceAsc' ? 'priceDesc' : 'priceAsc'),
              sort === 'priceAsc' ? up : sort === 'priceDesc' ? down : undefined,
              'right',
              'lg:w-[14%]',
            )}
            {header(t('marketOverview.colTracked'), sort === 'activity', () => onSortChange('activity'), sort === 'activity' ? down : undefined, 'right', 'lg:w-[14%]')}
            {header(t('marketOverview.colDts'), sort === 'fastest', () => onSortChange('fastest'), sort === 'fastest' ? up : undefined, 'left', 'pl-8')}
            <TableHead className="w-8" />
          </TableRow>
        </TableHeader>
        <TableBody>
          {items.map(item => {
            const { stats } = item;
            const label = `${formatMake(item.make)} ${item.model} ${item.computedGeneration}`;
            return (
              <TableRow
                key={`${item.make}-${item.model}-${item.computedGeneration}`}
                role="link"
                tabIndex={0}
                aria-label={label}
                onClick={() => navigate(analyticsPath(item))}
                onKeyDown={e => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault();
                    navigate(analyticsPath(item));
                  }
                }}
                className="cursor-pointer hover:bg-secondary/50 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring"
              >
                <TableCell>
                  <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
                    <BrandLogo make={item.make} className="w-6 h-6" />
                    <span className="font-medium text-foreground text-sm">
                      {formatMake(item.make)} {item.model}
                    </span>
                    <span className="px-2 py-0.5 rounded-md bg-primary/10 text-primary text-xs whitespace-nowrap">
                      {item.computedGeneration}
                    </span>
                    <SupplyCoverChip depth={depth?.get(depthKey(item.make, item.model))} />
                  </div>
                </TableCell>
                <TableCell className="text-right">
                  <div className="flex items-center justify-end gap-2">
                    <span className="text-sm font-medium text-foreground tabular-nums">{formatEur(stats.priceMedian)}</span>
                    <ConfidenceBars confidence={stats.priceConfidence} />
                  </div>
                </TableCell>
                {/* One sample-size figure rather than separate sold and active counts: the split is
                    how the stats are derived, not something the dealer should read as a metric. */}
                <TableCell className="text-right text-sm tabular-nums text-foreground">{formatNumber(stats.soldCount + stats.activeCount)}</TableCell>
                <TableCell className="pl-8">
                  <div className="flex items-center gap-2">
                    <ConfidenceBars confidence={stats.dtsConfidence} />
                    {stats.dtsMedian != null ? (
                      <>
                        <span className="w-40 shrink-0 text-sm text-foreground tabular-nums">
                          ~{stats.dtsMedian} {t('dashboard.days')}
                          <span className="text-muted-foreground text-xs ml-1">({stats.dtsP25}–{stats.dtsP75})</span>
                        </span>
                        {/* The same range, drawn: the band is the middle half of sales, the tick the median. */}
                        {stats.dtsP25 != null && stats.dtsP75 != null && (
                          <span className="relative hidden h-1.5 min-w-16 flex-1 rounded-full bg-secondary lg:block" aria-hidden>
                            <span
                              className="absolute inset-y-0 rounded-full bg-primary/50"
                              style={{ left: `${onScale(stats.dtsP25)}%`, width: `${onScale(stats.dtsP75) - onScale(stats.dtsP25)}%` }}
                            />
                            <span className="absolute -inset-y-0.5 w-0.5 rounded bg-foreground" style={{ left: `${onScale(stats.dtsMedian)}%` }} />
                          </span>
                        )}
                      </>
                    ) : (
                      <span className="text-xs text-muted-foreground">{t('stats.notEnoughVelocityData')}</span>
                    )}
                  </div>
                </TableCell>
                <TableCell className="w-8 pl-0">
                  <ChevronRight className="w-4 h-4 text-muted-foreground" />
                </TableCell>
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
    </div>
  );
};

export default SoldPerformanceTable;
