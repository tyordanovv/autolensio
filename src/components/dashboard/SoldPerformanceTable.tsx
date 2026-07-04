import { useState, useMemo } from 'react';
import { DashboardOverviewItem } from '@/types/dashboard';
import { Input } from '@/components/ui/input';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { Skeleton } from '@/components/ui/skeleton';
import { Search, ArrowUpDown } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useTranslation } from 'react-i18next';
import ConfidenceDot from './ConfidenceDot';

interface SoldPerformanceTableProps {
  data: DashboardOverviewItem[];
  isLoading: boolean;
}

type SortField = 'make' | 'model' | 'soldCount' | 'dtsMedian';
type SortDirection = 'asc' | 'desc';

const ITEMS_PER_PAGE = 10;

const SoldPerformanceTable = ({ data, isLoading }: SoldPerformanceTableProps) => {
  const { t } = useTranslation();
  const [search, setSearch] = useState('');
  const [sortField, setSortField] = useState<SortField>('soldCount');
  const [sortDirection, setSortDirection] = useState<SortDirection>('desc');
  const [visibleCount, setVisibleCount] = useState(ITEMS_PER_PAGE);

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
            </TableRow>
          </TableHeader>
          <TableBody>
            {visibleData.map((item) => {
              const { stats } = item;
              return (
                <TableRow key={`${item.make}-${item.model}-${item.computedGeneration}`}>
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
    </div>
  );
};

export default SoldPerformanceTable;
