import { useState } from 'react';
import { PriceDistributionView } from '@/types/dashboard';
import { Skeleton } from '@/components/ui/skeleton';
import { DollarSign } from 'lucide-react';
import { Button } from '@/components/ui/button';

interface PriceDistributionProps {
  data: PriceDistributionView[];
  isLoading: boolean;
}

const ITEMS_PER_PAGE = 10;

const formatPrice = (price: number) => {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    maximumFractionDigits: 0,
  }).format(price);
};

const PriceDistribution = ({ data, isLoading }: PriceDistributionProps) => {
  const [visibleCount, setVisibleCount] = useState(ITEMS_PER_PAGE);

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-8 w-48" />
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {[...Array(4)].map((_, i) => (
            <Skeleton key={i} className="h-32" />
          ))}
        </div>
      </div>
    );
  }

  const visibleData = data.slice(0, visibleCount);
  const hasMore = visibleCount < data.length;
  const maxPrice = Math.max(...data.map((d) => d.p75));

  return (
    <div className="space-y-4">
      <div>
        <h2 className="text-xl font-semibold text-foreground">Price Distribution</h2>
        <p className="text-sm text-muted-foreground">P25, Median, and P75 price points by model</p>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        {visibleData.map((item) => {
          const p25Width = (item.p25 / maxPrice) * 100;
          const medianWidth = (item.median / maxPrice) * 100;
          const p75Width = (item.p75 / maxPrice) * 100;

          return (
            <div
              key={`${item.make}-${item.model}-${item.computedGeneration}`}
              className="card-glass p-5"
            >
              <div className="flex items-start justify-between mb-4">
                <div>
                  <h3 className="font-semibold text-foreground">
                    {item.make} {item.model}
                  </h3>
                  <p className="text-sm text-primary">{item.computedGeneration}</p>
                </div>
                <div className="p-2 rounded-lg bg-primary/10">
                  <DollarSign className="w-4 h-4 text-primary" />
                </div>
              </div>

              <div className="space-y-3">
                <div className="space-y-1">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-muted-foreground">P25</span>
                    <span className="font-medium text-foreground">{formatPrice(item.p25)}</span>
                  </div>
                  <div className="h-2 bg-secondary rounded-full overflow-hidden">
                    <div
                      className="h-full bg-blue-500/60 rounded-full transition-all duration-500"
                      style={{ width: `${p25Width}%` }}
                    />
                  </div>
                </div>

                <div className="space-y-1">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-muted-foreground">Median</span>
                    <span className="font-semibold text-primary">{formatPrice(item.median)}</span>
                  </div>
                  <div className="h-3 bg-secondary rounded-full overflow-hidden">
                    <div
                      className="h-full bg-gradient-to-r from-primary to-primary/60 rounded-full transition-all duration-500"
                      style={{ width: `${medianWidth}%` }}
                    />
                  </div>
                </div>

                <div className="space-y-1">
                  <div className="flex items-center justify-between text-sm">
                    <span className="text-muted-foreground">P75</span>
                    <span className="font-medium text-foreground">{formatPrice(item.p75)}</span>
                  </div>
                  <div className="h-2 bg-secondary rounded-full overflow-hidden">
                    <div
                      className="h-full bg-green-500/60 rounded-full transition-all duration-500"
                      style={{ width: `${p75Width}%` }}
                    />
                  </div>
                </div>
              </div>

              <div className="mt-4 pt-3 border-t border-border">
                <div className="flex items-center justify-between text-xs text-muted-foreground">
                  <span>Price Range</span>
                  <span className="text-foreground font-medium">
                    {formatPrice(item.p75 - item.p25)}
                  </span>
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {hasMore && (
        <div className="flex justify-center">
          <Button
            variant="outline"
            onClick={() => setVisibleCount((c) => c + ITEMS_PER_PAGE)}
          >
            Show more ({data.length - visibleCount} remaining)
          </Button>
        </div>
      )}
    </div>
  );
};

export default PriceDistribution;
