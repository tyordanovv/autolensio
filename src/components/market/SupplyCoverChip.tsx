import { useTranslation } from 'react-i18next';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import type { ModelSignal } from '@/types/market';
import { TIER_STYLE, formatCover, importsPerMonth } from '@/lib/marketSignals';
import { formatNumber } from '@/lib/format';
import { cn } from '@/lib/utils';

interface SupplyCoverChipProps {
  depth: ModelSignal | undefined;
  className?: string;
}

/**
 * Model-level supply cover on a dashboard row: "Тънко предлагане" / "Нормално" / "Наситено".
 * Renders nothing when the model has no cover (floored scrape, too new, too few imports): a row of
 * "no data" pills across a long table says nothing a dealer can act on, and the model page
 * explains the reason for the one model they open.
 */
const SupplyCoverChip = ({ depth, className }: SupplyCoverChipProps) => {
  const { t, i18n } = useTranslation();
  if (!depth?.depthTier || depth.supplyCoverMonths == null) return null;

  return (
    <TooltipProvider>
      <Tooltip>
        <TooltipTrigger asChild>
          <span
            onClick={e => e.stopPropagation()}
            className={cn(
              'inline-flex items-center px-2 py-0.5 rounded-full border text-[11px] font-medium whitespace-nowrap cursor-help',
              TIER_STYLE[depth.depthTier],
              className,
            )}
          >
            {t(`marketDepth.tier${depth.depthTier}`)}
          </span>
        </TooltipTrigger>
        <TooltipContent className="max-w-64 text-xs leading-relaxed">
          <p className="font-medium">
            {t('marketDepth.chipDetail', {
              months: formatCover(depth.supplyCoverMonths, i18n.language),
              imports: formatNumber(importsPerMonth(depth.usedImports12m)),
            })}
          </p>
          <p className="text-muted-foreground mt-1">{t('marketSignals.coverInfo')}</p>
        </TooltipContent>
      </Tooltip>
    </TooltipProvider>
  );
};

export default SupplyCoverChip;
