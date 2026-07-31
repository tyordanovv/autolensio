import { useMemo, useState } from 'react';
import { DashboardOverviewItem } from '@/types/dashboard';
import { Skeleton } from '@/components/ui/skeleton';
import { Input } from '@/components/ui/input';
import { Activity, HelpCircle, AlertTriangle, Search } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useTranslation } from 'react-i18next';
import BrandLogo from './BrandLogo';

interface ActivityCardsProps {
  data: DashboardOverviewItem[];
  isLoading: boolean;
}

// One full row of the lg 3-column grid by default; expand two rows at a time.
const INITIAL_VISIBLE = 3;
const LOAD_MORE_STEP = 6;

const ActivityCards = ({ data, isLoading }: ActivityCardsProps) => {
  const { t } = useTranslation();
  const [search, setSearch] = useState('');
  const [visibleCount, setVisibleCount] = useState(INITIAL_VISIBLE);

  const filteredData = useMemo(() => {
    const q = search.toLowerCase();
    return data.filter(
      (item) =>
        item.make.toLowerCase().includes(q) ||
        item.model.toLowerCase().includes(q) ||
        item.computedGeneration.toLowerCase().includes(q)
    );
  }, [data, search]);

  if (isLoading) {
    return (
      <div className="space-y-4">
        <Skeleton className="h-8 w-48" />
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-4">
          {[...Array(6)].map((_, i) => (
            <Skeleton key={i} className="h-40" />
          ))}
        </div>
      </div>
    );
  }

  const visibleData = filteredData.slice(0, visibleCount);
  const hasMore = visibleCount < filteredData.length;

  return (
    <div className="space-y-4">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-lg sm:text-xl font-semibold text-foreground">{t('activity.title')}</h2>
          <p className="text-xs sm:text-sm text-muted-foreground">{t('activity.subtitle')}</p>
        </div>
        <div className="relative w-full sm:w-64">
          <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-muted-foreground" />
          <Input
            placeholder={t('soldPerformance.searchPlaceholder')}
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setVisibleCount(INITIAL_VISIBLE);
            }}
            className="pl-10 input-automotive"
          />
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3 sm:gap-4">
        {visibleData.map((item) => {
          const { stats } = item;
          const totalActivity = stats.activeCount + stats.soldCount;
          const soldPercentage = totalActivity > 0 ? (stats.soldCount / totalActivity) * 100 : 0;

          return (
            <div
              key={`${item.make}-${item.model}-${item.computedGeneration}`}
              className="card-glass p-4 sm:p-5 hover:border-primary/30 transition-colors"
            >
              <div className="flex items-start justify-between mb-3 sm:mb-4">
                <div className="flex items-start gap-2 min-w-0">
                  <BrandLogo make={item.make} className="w-8 h-8 mt-0.5" />
                  <div className="min-w-0">
                    <h3 className="font-semibold text-foreground truncate">{item.make}</h3>
                    <p className="text-sm text-muted-foreground truncate">
                      {item.model} <span className="text-primary">({item.computedGeneration})</span>
                    </p>
                  </div>
                </div>
                {item.inventoryTrap ? (
                  <TooltipProvider>
                    <Tooltip>
                      <TooltipTrigger asChild>
                        <div className="p-2 rounded-lg bg-yellow-500/10 flex-shrink-0 cursor-help">
                          <AlertTriangle className="w-4 h-4 text-yellow-500" />
                        </div>
                      </TooltipTrigger>
                      <TooltipContent className="max-w-64 text-xs leading-relaxed">
                        {t('activity.inventoryTrap')}
                      </TooltipContent>
                    </Tooltip>
                  </TooltipProvider>
                ) : (
                  <div className="p-2 rounded-lg bg-primary/10 flex-shrink-0">
                    <Activity className="w-4 h-4 text-primary" />
                  </div>
                )}
              </div>

              <div className="space-y-2 sm:space-y-3">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <div className="w-2 h-2 rounded-full bg-blue-500" />
                    <span className="text-xs sm:text-sm text-muted-foreground">{t('activity.active')}</span>
                  </div>
                  <span className="font-semibold text-foreground">{stats.activeCount}</span>
                </div>

                <div className="h-2 bg-secondary rounded-full overflow-hidden">
                  <div
                    className="h-full bg-gradient-to-r from-primary to-primary/60 transition-all duration-500"
                    style={{ width: `${soldPercentage}%` }}
                  />
                </div>

                <div className="flex items-center justify-between text-xs">
                  <div className="flex items-center gap-1 text-muted-foreground">
                    <span>{t('activity.sellThroughRate')}</span>
                    <TooltipProvider>
                      <Tooltip>
                        <TooltipTrigger asChild>
                          <HelpCircle className="w-3.5 h-3.5 opacity-50 hover:opacity-100 cursor-help transition-opacity" />
                        </TooltipTrigger>
                        <TooltipContent className="max-w-64 text-xs leading-relaxed">
                          {t('activity.sellThroughInfo')}
                        </TooltipContent>
                      </Tooltip>
                    </TooltipProvider>
                  </div>
                  <span className="text-primary font-medium">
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
          <Button variant="outline" onClick={() => setVisibleCount((c) => c + LOAD_MORE_STEP)}>
            {t('activity.showMore')} ({filteredData.length - visibleCount} {t('activity.remaining')})
          </Button>
        </div>
      )}

      {filteredData.length === 0 && (
        <div className="text-center py-8 text-muted-foreground">
          {t('soldPerformance.noResults')} "{search}"
        </div>
      )}
    </div>
  );
};

export default ActivityCards;
