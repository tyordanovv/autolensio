import { useState } from 'react';
import { Activity90dView } from '@/types/dashboard';
import { Skeleton } from '@/components/ui/skeleton';
import { Activity, TrendingUp } from 'lucide-react';
import { Button } from '@/components/ui/button';

interface ActivityCardsProps {
  data: Activity90dView[];
  isLoading: boolean;
}

const ITEMS_PER_PAGE = 9;

const ActivityCards = ({ data, isLoading }: ActivityCardsProps) => {
  const [visibleCount, setVisibleCount] = useState(ITEMS_PER_PAGE);

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-8 w-48" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {[...Array(6)].map((_, i) => (
            <Skeleton key={i} className="h-40" />
          ))}
        </div>
      </div>
    );
  }

  const visibleData = data.slice(0, visibleCount);
  const hasMore = visibleCount < data.length;

  return (
    <div className="space-y-4">
      <div>
        <h2 className="text-xl font-semibold text-foreground">90-Day Activity</h2>
        <p className="text-sm text-muted-foreground">Active listings vs. sold in the last 90 days</p>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
        {visibleData.map((item) => {
          const totalActivity = item.active + item.soldLast90d;
          const soldPercentage = totalActivity > 0 ? (item.soldLast90d / totalActivity) * 100 : 0;

          return (
            <div
              key={`${item.make}-${item.model}-${item.computedGeneration}`}
              className="card-glass p-5 hover:border-primary/30 transition-colors"
            >
              <div className="flex items-start justify-between mb-4">
                <div>
                  <h3 className="font-semibold text-foreground">{item.make}</h3>
                  <p className="text-sm text-muted-foreground">
                    {item.model} <span className="text-primary">({item.computedGeneration})</span>
                  </p>
                </div>
                <div className="p-2 rounded-lg bg-primary/10">
                  <Activity className="w-4 h-4 text-primary" />
                </div>
              </div>

              <div className="space-y-3">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <div className="w-2 h-2 rounded-full bg-blue-500" />
                    <span className="text-sm text-muted-foreground">Active</span>
                  </div>
                  <span className="font-semibold text-foreground">{item.active}</span>
                </div>

                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <div className="w-2 h-2 rounded-full bg-green-500" />
                    <span className="text-sm text-muted-foreground">Sold (90d)</span>
                  </div>
                  <span className="font-semibold text-green-500">{item.soldLast90d}</span>
                </div>

                <div className="h-2 bg-secondary rounded-full overflow-hidden">
                  <div
                    className="h-full bg-gradient-to-r from-primary to-primary/60 transition-all duration-500"
                    style={{ width: `${soldPercentage}%` }}
                  />
                </div>

                <div className="flex items-center justify-between text-xs">
                  <span className="text-muted-foreground">Sell-through rate</span>
                  <span className="text-primary font-medium flex items-center gap-1">
                    <TrendingUp className="w-3 h-3" />
                    {soldPercentage.toFixed(1)}%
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

export default ActivityCards;
