import { useNavigate } from 'react-router-dom';
import { DashboardOverviewItem } from '@/types/dashboard';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { ArrowDown, ArrowUp, ArrowUpDown, ChevronRight } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useTranslation } from 'react-i18next';
import ConfidenceDot from './ConfidenceDot';
import BrandLogo from './BrandLogo';
import { formatEur, formatMake, formatNumber } from '@/lib/format';
import { MarketSort, analyticsPath } from './marketSort';

interface SoldPerformanceTableProps {
  items: DashboardOverviewItem[];
  sort: MarketSort;
  onSortChange: (sort: MarketSort) => void;
}

/**
 * The table view of "Market by model". A row goes straight to the model's analytics — it used
 * to open a popup repeating four of the numbers below and ask for a second click.
 */
const SoldPerformanceTable = ({ items, sort, onSortChange }: SoldPerformanceTableProps) => {
  const { t } = useTranslation();
  const navigate = useNavigate();

  const header = (label: string, active: boolean, onClick: () => void, icon?: React.ReactNode, align: 'left' | 'right' = 'left') => (
    <TableHead className={align === 'right' ? 'text-right' : undefined}>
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
            {header(t('soldPerformance.vehicle'), sort === 'name', () => onSortChange('name'), sort === 'name' ? down : undefined)}
            {header(
              t('marketOverview.colPrice'),
              sort === 'priceAsc' || sort === 'priceDesc',
              () => onSortChange(sort === 'priceAsc' ? 'priceDesc' : 'priceAsc'),
              sort === 'priceAsc' ? up : sort === 'priceDesc' ? down : undefined,
              'right',
            )}
            {header(t('marketOverview.colSold'), sort === 'activity', () => onSortChange('activity'), sort === 'activity' ? down : undefined, 'right')}
            <TableHead className="text-right text-xs sm:text-sm font-medium text-muted-foreground">
              {t('marketOverview.colActive')}
            </TableHead>
            {header(t('marketOverview.colDts'), sort === 'fastest', () => onSortChange('fastest'), sort === 'fastest' ? up : undefined)}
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
                  </div>
                </TableCell>
                <TableCell className="text-right">
                  <div className="flex items-center justify-end gap-2">
                    <span className="text-sm text-foreground tabular-nums">{formatEur(stats.priceMedian)}</span>
                    <ConfidenceDot confidence={stats.priceConfidence} />
                  </div>
                </TableCell>
                <TableCell className="text-right text-sm tabular-nums text-foreground">{formatNumber(stats.soldCount)}</TableCell>
                <TableCell className="text-right text-sm tabular-nums text-foreground">{formatNumber(stats.activeCount)}</TableCell>
                <TableCell>
                  <div className="flex items-center gap-2">
                    <ConfidenceDot confidence={stats.dtsConfidence} />
                    {stats.dtsMedian != null ? (
                      <span className="text-sm text-foreground tabular-nums">
                        ~{stats.dtsMedian} {t('dashboard.days')}
                        <span className="text-muted-foreground text-xs ml-1">({stats.dtsP25}–{stats.dtsP75})</span>
                      </span>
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
