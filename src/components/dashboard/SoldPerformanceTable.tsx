import { useState, useMemo } from 'react';
import { SoldPerformanceView } from '@/types/dashboard';
import { Input } from '@/components/ui/input';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { Skeleton } from '@/components/ui/skeleton';
import { Search, ArrowUpDown, TrendingUp, TrendingDown } from 'lucide-react';
import { Button } from '@/components/ui/button';

interface SoldPerformanceTableProps {
  data: SoldPerformanceView[];
  isLoading: boolean;
}

type SortField = 'make' | 'model' | 'soldUnits' | 'avgDaysToSell';
type SortDirection = 'asc' | 'desc';

const ITEMS_PER_PAGE = 10;

const SoldPerformanceTable = ({ data, isLoading }: SoldPerformanceTableProps) => {
  const [search, setSearch] = useState('');
  const [sortField, setSortField] = useState<SortField>('soldUnits');
  const [sortDirection, setSortDirection] = useState<SortDirection>('desc');
  const [visibleCount, setVisibleCount] = useState(ITEMS_PER_PAGE);

  const filteredAndSortedData = useMemo(() => {
    let result = data.filter(
      (item) =>
        item.make.toLowerCase().includes(search.toLowerCase()) ||
        item.model.toLowerCase().includes(search.toLowerCase()) ||
        item.computedGeneration.toLowerCase().includes(search.toLowerCase())
    );

    result.sort((a, b) => {
      const aValue = a[sortField];
      const bValue = b[sortField];
      const modifier = sortDirection === 'asc' ? 1 : -1;

      if (typeof aValue === 'string' && typeof bValue === 'string') {
        return aValue.localeCompare(bValue) * modifier;
      }
      return ((aValue as number) - (bValue as number)) * modifier;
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
      <div className="card-glass p-6 space-y-4">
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
    <div className="card-glass p-6">
      <div className="flex flex-col sm:flex-row items-start sm:items-center justify-between gap-4 mb-6">
        <div>
          <h2 className="text-xl font-semibold text-foreground">Sold Performance</h2>
          <p className="text-sm text-muted-foreground">Track sales metrics by make and model</p>
        </div>
        <div className="relative w-full sm:w-64">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
          <Input
            placeholder="Search make, model..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="pl-10 input-automotive"
          />
        </div>
      </div>

      <div className="rounded-lg border border-border overflow-hidden">
        <Table>
          <TableHeader>
            <TableRow className="bg-secondary/50 hover:bg-secondary/50">
              <TableHead>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => handleSort('make')}
                  className="font-medium text-muted-foreground hover:text-foreground -ml-3"
                >
                  Make
                  <ArrowUpDown className="ml-2 h-4 w-4" />
                </Button>
              </TableHead>
              <TableHead>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => handleSort('model')}
                  className="font-medium text-muted-foreground hover:text-foreground -ml-3"
                >
                  Model
                  <ArrowUpDown className="ml-2 h-4 w-4" />
                </Button>
              </TableHead>
              <TableHead>Generation</TableHead>
              <TableHead>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => handleSort('soldUnits')}
                  className="font-medium text-muted-foreground hover:text-foreground -ml-3"
                >
                  Sold Units
                  <ArrowUpDown className="ml-2 h-4 w-4" />
                </Button>
              </TableHead>
              <TableHead>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => handleSort('avgDaysToSell')}
                  className="font-medium text-muted-foreground hover:text-foreground -ml-3"
                >
                  Avg Days to Sell
                  <ArrowUpDown className="ml-2 h-4 w-4" />
                </Button>
              </TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {visibleData.map((item, index) => (
              <TableRow key={`${item.make}-${item.model}-${item.computedGeneration}`}>
                <TableCell className="font-medium text-foreground">{item.make}</TableCell>
                <TableCell className="text-foreground">{item.model}</TableCell>
                <TableCell>
                  <span className="px-2 py-1 rounded-md bg-primary/10 text-primary text-sm">
                    {item.computedGeneration}
                  </span>
                </TableCell>
                <TableCell>
                  <div className="flex items-center gap-2">
                    <span className="font-semibold text-foreground">{item.soldUnits}</span>
                  </div>
                </TableCell>
                <TableCell>
                  <span
                    className={`font-medium ${
                      item.avgDaysToSell <= 25
                        ? 'text-green-500'
                        : item.avgDaysToSell <= 35
                        ? 'text-yellow-500'
                        : 'text-red-500'
                    }`}
                  >
                    {item.avgDaysToSell} days
                  </span>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>

      {hasMore && (
        <div className="flex justify-center mt-4">
          <Button
            variant="outline"
            onClick={() => setVisibleCount((c) => c + ITEMS_PER_PAGE)}
          >
            Show more ({filteredAndSortedData.length - visibleCount} remaining)
          </Button>
        </div>
      )}

      {filteredAndSortedData.length === 0 && (
        <div className="text-center py-8 text-muted-foreground">
          No results found for "{search}"
        </div>
      )}
    </div>
  );
};

export default SoldPerformanceTable;
