import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { ArrowRight, HelpCircle, Landmark } from 'lucide-react';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useMarketDepth } from '@/hooks/useDashboard';
import { SIGNAL_TITLE_KEY, TIER_STYLE, depthKey, formatCover, importsChangeText, importsPerMonth } from '@/lib/marketSignals';
import { formatMake, formatMonthLong, formatNumber } from '@/lib/format';
import { cn } from '@/lib/utils';

const Info = ({ text }: { text: string }) => (
  <Tooltip>
    <TooltipTrigger asChild>
      <button type="button" aria-label={text} className="text-muted-foreground">
        <HelpCircle className="w-3.5 h-3.5 opacity-50 hover:opacity-100 cursor-help transition-opacity" />
      </button>
    </TooltipTrigger>
    <TooltipContent className="max-w-64 text-xs leading-relaxed">{text}</TooltipContent>
  </Tooltip>
);

interface ModelDepthStripProps {
  make: string;
  model: string;
}

/**
 * The two national-market figures for the model on its analytics page: used imports a month (with
 * the trend when it is beyond noise) and supply cover. Deliberately labelled as model level and
 * kept apart from the generation's own headline numbers: the registry has no generation. Hidden
 * while there is no run or the model has never been seen by one.
 */
const ModelDepthStrip = ({ make, model }: ModelDepthStripProps) => {
  const { t, i18n } = useTranslation();
  const { data } = useMarketDepth();
  const row = data?.models.find(m => depthKey(m.make, m.model) === depthKey(make, model));
  if (!data?.asOf || !row) return null;

  const showImports = row.usedImports12m > 0 && row.exclusion !== 'UNMAPPED';
  const hasCover = row.supplyCoverMonths != null && row.depthTier != null;
  const change = importsChangeText(t, row);

  return (
    <TooltipProvider>
      <div className="card-glass px-5 py-4 sm:px-7 animate-fade-in">
        <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
          <div className="flex items-center gap-2 text-xs font-semibold uppercase tracking-wide text-muted-foreground">
            <Landmark className="w-4 h-4 text-primary" aria-hidden />
            {t('marketDepth.stripTitle', { model: `${formatMake(make)} ${model}` })}
          </div>
          <Link to="/market-signals" className="inline-flex items-center gap-1 text-xs text-primary hover:underline">
            {t('marketDepth.seeSignals')} <ArrowRight className="w-3 h-3" aria-hidden />
          </Link>
        </div>
        {/* Two columns only when there are two figures. Without supply cover the second column
            used to hold a single sentence beside an empty half; the reason now runs under the
            imports figure at full width. */}
        <div className={cn('grid grid-cols-1 gap-4', hasCover && 'sm:grid-cols-2 sm:divide-x divide-border/60')}>
          <div>
            <div className="flex items-center gap-1.5 mb-1">
              <span className="text-sm text-muted-foreground">{t('marketDepth.importsLabel')}</span>
              <Info text={t('marketDepth.importsInfo')} />
            </div>
            {showImports ? (
              <p className="text-lg font-semibold text-foreground tabular-nums">
                {t('marketSignals.importsPerMonth', { n: formatNumber(importsPerMonth(row.usedImports12m)) })}
                {change && <span className="ml-2 text-sm font-normal text-muted-foreground">· {change}</span>}
              </p>
            ) : (
              <p className="text-sm text-muted-foreground">{t('marketDepth.excludedUNMAPPED')}</p>
            )}
          </div>
          {hasCover && row.supplyCoverMonths != null && row.depthTier ? (
            <div className="sm:pl-6">
              <div className="flex items-center gap-1.5 mb-1">
                <span className="text-sm text-muted-foreground">{t('marketDepth.coverLabel')}</span>
                <Info text={t('marketSignals.listingsInfo')} />
              </div>
              <>
                <p className="text-lg font-semibold text-foreground tabular-nums flex flex-wrap items-center gap-2">
                  {t('marketDepth.coverValue', { n: formatCover(row.supplyCoverMonths, i18n.language) })}
                  <span className={cn('px-2 py-0.5 rounded-full border text-xs font-medium', TIER_STYLE[row.depthTier])}>
                    {t(`marketDepth.tier${row.depthTier}`)}
                  </span>
                </p>
                <p className="text-xs text-muted-foreground mt-1">
                  {t('marketDepth.listingsNow', { n: formatNumber(row.activeCount) })} {t(`marketDepth.tier${row.depthTier}Explain`)}
                </p>
              </>
            </div>
          ) : (
            // UNMAPPED already explains itself in the imports column above.
            row.exclusion !== 'UNMAPPED' && (
              <p className="max-w-3xl text-sm text-muted-foreground">
                <span className="font-medium text-foreground">{t('marketDepth.coverLabel')}:</span>{' '}
                {t(`marketDepth.excluded${row.exclusion ?? 'LOW_IMPORTS'}`, { year: row.scopeFloorYear })}
              </p>
            )
          )}
        </div>
        {row.signal && (
          <p className="mt-4 text-sm text-foreground">
            <span className="text-muted-foreground">{t('marketDepth.signalLabel')}:</span>{' '}
            <Link to="/market-signals" className="font-medium text-primary hover:underline">{t(SIGNAL_TITLE_KEY[row.signal])}</Link>
          </p>
        )}
        {data.importsTo && (
          <p className="text-xs text-muted-foreground mt-3">
            {t('marketDepth.source', { month: formatMonthLong(data.importsTo, i18n.language) })}
          </p>
        )}
      </div>
    </TooltipProvider>
  );
};

export default ModelDepthStrip;
