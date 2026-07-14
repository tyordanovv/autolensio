import { useState, useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { DashboardOverviewItem } from '@/types/dashboard';
import { Input } from '@/components/ui/input';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { Skeleton } from '@/components/ui/skeleton';
import { Search, ArrowUpDown, ChevronRight, ArrowRight } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { useTranslation } from 'react-i18next';
import ConfidenceDot from './ConfidenceDot';

interface SoldPerformanceTableProps {
  data: DashboardOverviewItem[];
  isLoading: boolean;
}

type SortField = 'make' | 'model' | 'soldCount' | 'dtsMedian';
type SortDirection = 'asc' | 'desc';

const ITEMS_PER_PAGE = 10;

const formatPrice = (price: number) =>
  new Intl.NumberFormat('en-US', { style: 'currency', currency: 'EUR', maximumFractionDigits: 0 }).format(price);

const SoldPerformanceTable = ({ data, isLoading }: SoldPerformanceTableProps) => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [sortField, setSortField] = useState<SortField>('soldCount');
  const [sortDirection, setSortDirection] = useState<SortDirection>('desc');
  const [visibleCount, setVisibleCount] = useState(ITEMS_PER_PAGE);
  const [selected, setSelected] = useState<DashboardOverviewItem | null>(null);

  const filteredAndSortedData = useMemo(() => {
    const result = data.filter(
      (item) =>
        item.make.toLowerCase().includes(search.toLowerCase()) ||
        item.model.toLowerCase().includes(search.toLowerCase()) ||
        item.computedGeneration.toLowerCase().includes(search.toLowerCase())
    );

    result.sort((a, b) => {
      const modifier = sortDirection === 'asc' ? 1 : -1;

      if (sortField === 'make' || sortField === 'model') {
        return a[sortField].localeCompare(b[sortField]) * modifier;
      }
      if (sortField === 'soldCount') {
        return (a.stats.soldCount - b.stats.soldCount) * modifier;
      }
      // dtsMedian: nulls always sort last regardless of direction
      const aVal = a.stats.dtsMedian;
      const bVal = b.stats.dtsMedian;
      if (aVal == null && bVal == null) return 0;
      if (aVal == null) return 1;
      if (bVal == null) return -1;
      return (aVal - bVal) * modifier;
    });

    return result;
  }, [data, search, sortField, sortDirection]);

  const visibleData = filteredAndSortedData.slice(0, visibleCount);
  const hasMore = visibleCount < filteredAndSortedData.length;

  const handleSort = (field: SortField) => {
    if (sortField === field) {
      setSortDirection(sortDirection === 'asc' ? 'desc' : 'asc');
    } else {
      setSortField(field);
      setSortDirection('desc');
    }
  };

  const openAnalytics = (item: DashboardOverviewItem) => {
    navigate(
      `/analytics/${encodeURIComponent(item.make)}/${encodeURIComponent(item.model)}/${encodeURIComponent(item.computedGeneration)}`
    );
  };

  if (isLoading) {
    return (
      <div className="card-glass p-4 sm:p-6 space-y-4">
        <div className="flex items-center justify-between">
          <Skeleton className="h-8 w-48" />
          <Skeleton className="h-10 w-64" />
        </div>
        <div className="space-y-3">
          {[...Array(5)].map((_, i) => (
            <Skeleton key={i} className="h-14 w-full" />
          ))}
        </div>
      </div>
    );
  }

  return (
    <div className="card-glass p-4 sm:p-6">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between mb-4 sm:mb-6">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-foreground">{t('soldPerformance.title')}</h2>
          <p className="text-xs sm:text-sm text-muted-foreground">{t('soldPerformance.subtitle')}</p>
          <p className="text-xs text-muted-foreground/80 mt-0.5">{t('soldPerformance.rowHint')}</p>
        </div>
        <div className="relative w-full sm:w-64">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
          <Input
            placeholder={t('soldPerformance.searchPlaceholder')}
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="pl-10 input-automotive"
          />
        </div>
      </div>

      <div className="rounded-lg border border-border overflow-x-auto -mx-4 sm:mx-0">
        <Table>
          <TableHeader>
            <TableRow className="bg-secondary/50 hover:bg-secondary/50">
              <TableHead>
                <Button variant="ghost" size="sm" onClick={() => handleSort('make')} className="font-medium text-muted-foreground hover:text-foreground -ml-3 text-xs sm:text-sm">
                  {t('soldPerformance.make')} <ArrowUpDown className="ml-1 sm:ml-2 h-3 w-3 sm:h-4 sm:w-4" />
                </Button>
              </TableHead>
              <TableHead>
                <Button variant="ghost" size="sm" onClick={() => handleSort('model')} className="font-medium text-muted-foreground hover:text-foreground -ml-3 text-xs sm:text-sm">
                  {t('soldPerformance.model')} <ArrowUpDown className="ml-1 sm:ml-2 h-3 w-3 sm:h-4 sm:w-4" />
                </Button>
              </TableHead>
              <TableHead className="hidden sm:table-cell">{t('soldPerformance.generation')}</TableHead>
              <TableHead>
                <Button variant="ghost" size="sm" onClick={() => handleSort('soldCount')} className="font-medium text-muted-foreground hover:text-foreground -ml-3 text-xs sm:text-sm">
                  {t('soldPerformance.soldUnits')} <ArrowUpDown className="ml-1 sm:ml-2 h-3 w-3 sm:h-4 sm:w-4" />
                </Button>
              </TableHead>
              <TableHead>
                <Button variant="ghost" size="sm" onClick={() => handleSort('dtsMedian')} className="font-medium text-muted-foreground hover:text-foreground -ml-3 text-xs sm:text-sm">
                  {t('soldPerformance.avgDaysToSell')} <ArrowUpDown className="ml-1 sm:ml-2 h-3 w-3 sm:h-4 sm:w-4" />
                </Button>
              </TableHead>
              <TableHead className="w-8" />
            </TableRow>
          </TableHeader>
          <TableBody>
            {visibleData.map((item) => {
              const { stats } = item;
              return (
                <TableRow
                  key={`${item.make}-${item.model}-${item.computedGeneration}`}
                  role="button"
                  tabIndex={0}
                  aria-label={`${item.make} ${item.model} ${item.computedGeneration}`}
                  onClick={() => setSelected(item)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' || e.key === ' ') {
                      e.preventDefault();
                      setSelected(item);
                    }
                  }}
                  className="cursor-pointer hover:bg-secondary/50 focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring"
                >
                  <TableCell className="font-medium text-foreground text-xs sm:text-sm">{item.make}</TableCell>
                  <TableCell className="text-foreground text-xs sm:text-sm">{item.model}</TableCell>
                  <TableCell className="hidden sm:table-cell">
                    <span className="px-2 py-1 rounded-md bg-primary/10 text-primary text-xs sm:text-sm">
                      {item.computedGeneration}
                    </span>
                  </TableCell>
                  <TableCell>
                    <span className="font-semibold text-foreground text-xs sm:text-sm">{stats.soldCount}</span>
                  </TableCell>
                  <TableCell>
                    <div className="flex items-center gap-2">
                      <ConfidenceDot confidence={stats.dtsConfidence} soldCount={stats.soldCount} />
                      {stats.dtsMedian != null ? (
                        <span className="font-medium text-xs sm:text-sm text-foreground">
                          ~{stats.dtsMedian} {t('dashboard.days')} ({stats.dtsP25}–{stats.dtsP75})
                        </span>
                      ) : (
                        <span className="text-xs sm:text-sm text-muted-foreground">
                          {t('stats.notEnoughVelocityData')}
                        </span>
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

      {hasMore && (
        <div className="flex justify-center mt-4">
          <Button variant="outline" onClick={() => setVisibleCount((c) => c + ITEMS_PER_PAGE)}>
            {t('soldPerformance.showMore')} ({filteredAndSortedData.length - visibleCount} {t('soldPerformance.remaining')})
          </Button>
        </div>
      )}

      {filteredAndSortedData.length === 0 && (
        <div className="text-center py-8 text-muted-foreground">
          {t('soldPerformance.noResults')} "{search}"
        </div>
      )}

      <Dialog open={selected != null} onOpenChange={(open) => !open && setSelected(null)}>
        <DialogContent className="sm:max-w-md">
          {selected && (
            <>
              <DialogHeader>
                <DialogTitle className="flex flex-wrap items-center gap-2">
                  {selected.make} {selected.model}
                  <span className="px-2 py-0.5 rounded-md bg-primary/10 text-primary text-sm font-medium">
                    {selected.computedGeneration}
                  </span>
                </DialogTitle>
                <DialogDescription>{t('soldPerformance.dialogSubtitle')}</DialogDescription>
              </DialogHeader>

              <div className="grid grid-cols-2 gap-3">
                <div className="rounded-lg border border-border p-3">
                  <p className="text-xs text-muted-foreground">{t('soldPerformance.soldUnits')}</p>
                  <p className="text-lg font-semibold text-foreground mt-1">{selected.stats.soldCount}</p>
                </div>
                <div className="rounded-lg border border-border p-3">
                  <p className="text-xs text-muted-foreground">{t('activity.active')}</p>
                  <p className="text-lg font-semibold text-foreground mt-1">{selected.stats.activeCount}</p>
                </div>
                <div className="rounded-lg border border-border p-3">
                  <p className="text-xs text-muted-foreground">{t('soldPerformance.avgDaysToSell')}</p>
                  <p className="text-lg font-semibold text-foreground mt-1">
                    {selected.stats.dtsMedian != null
                      ? `~${selected.stats.dtsMedian} ${t('dashboard.days')}`
                      : '—'}
                  </p>
                </div>
                <div className="rounded-lg border border-border p-3">
                  <p className="text-xs text-muted-foreground">{t('priceDistribution.priceMarket')}</p>
                  <p className="text-lg font-semibold text-foreground mt-1">
                    {selected.stats.priceMedian != null ? formatPrice(selected.stats.priceMedian) : '—'}
                  </p>
                </div>
              </div>

              <Button className="w-full" onClick={() => openAnalytics(selected)}>
                {t('soldPerformance.openAnalytics')}
                <ArrowRight className="ml-2 h-4 w-4" />
              </Button>
            </>
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
};

export default SoldPerformanceTable;
