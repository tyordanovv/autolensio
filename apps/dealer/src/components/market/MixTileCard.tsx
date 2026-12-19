import { useTranslation } from 'react-i18next';
import { HelpCircle } from 'lucide-react';
import { Tooltip, TooltipContent, TooltipTrigger } from '@/components/ui/tooltip';
import type { MixTile } from '@/types/market';

/**
 * One share of the used-car imports (МВР) against its baseline year: hybrids, EVs, diesel, cars
 * over ten years. Shown on the overview and under "Пазарни тенденции"; needs a TooltipProvider above.
 */
const MixTileCard = ({ tile }: { tile: MixTile }) => {
  const { t, i18n } = useTranslation();
  const num = (v: number) => v.toLocaleString(i18n.language === 'en' ? 'en-GB' : 'bg-BG', { maximumFractionDigits: 1 });
  const delta = tile.baselinePct == null ? null : Math.round((tile.latestPct - tile.baselinePct) * 10) / 10;
  return (
    <div className="card-glass p-4">
      <div className="flex items-center gap-1.5">
        <p className="text-sm text-muted-foreground">{t(`marketSignals.mix${tile.key}`)}</p>
        {tile.key === 'HYBRID' && (
          <Tooltip>
            <TooltipTrigger asChild>
              <button type="button" aria-label={t('marketSignals.mixHYBRIDInfo')} className="text-muted-foreground">
                <HelpCircle className="w-3.5 h-3.5 opacity-50 hover:opacity-100 cursor-help transition-opacity" />
              </button>
            </TooltipTrigger>
            <TooltipContent className="max-w-64 text-xs leading-relaxed">{t('marketSignals.mixHYBRIDInfo')}</TooltipContent>
          </Tooltip>
        )}
      </div>
      <p className="text-2xl font-bold text-foreground tabular-nums mt-1">
        {num(tile.latestPct)}%
        {delta != null && delta !== 0 && (
          <span className="ml-2 text-sm font-medium text-muted-foreground">
            {delta > 0 ? '↑' : '↓'} {num(Math.abs(delta))} {t('marketSignals.pp')}
          </span>
        )}
      </p>
      <p className="text-xs text-muted-foreground mt-1">
        {t('marketSignals.mixShare')}
        {tile.baselinePct != null && tile.baselineYear != null && (
          <> · {t('marketSignals.mixBaseline', { year: tile.baselineYear, pct: num(tile.baselinePct) })}</>
        )}
      </p>
    </div>
  );
};

export default MixTileCard;
