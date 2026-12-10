import { Confidence } from '@/types/dashboard';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useTranslation } from 'react-i18next';
import { cn } from '@/lib/utils';

const LEVEL: Record<Confidence, number> = { GREEN: 3, AMBER: 2, RED: 1 };
const HEIGHT = ['h-[5px]', 'h-2', 'h-[11px]'];

/**
 * The glyph alone: three rising bars, filled up to the confidence level, in one neutral colour.
 * It used to be a green / amber / red dot, which read as "good / so-so / bad" for the car and
 * was told apart by hue alone. How much data sits behind a number is not a verdict on the
 * number, so it gets a shape (like a signal-strength icon) and colour stays free for verdicts.
 */
export const ConfidenceGlyph = ({ confidence, className }: { confidence: Confidence; className?: string }) => (
  <span className={cn('inline-flex h-[11px] shrink-0 items-end gap-[2px]', className)} aria-hidden>
    {HEIGHT.map((height, i) => (
      <span
        key={height}
        className={cn('w-[3px] rounded-[1px]', height, i < LEVEL[confidence] ? 'bg-foreground/70' : 'bg-foreground/20')}
      />
    ))}
  </span>
);

interface ConfidenceBarsProps {
  confidence: Confidence;
}

/**
 * How much to trust the number next to it — said qualitatively, not as a sample size. The
 * tooltip used to read "based on 42 sold cars", which invited the reader to second-guess the
 * figure by eyeballing the count. The bars already carry that judgement; the count only
 * added doubt without telling anyone what to do about it.
 */
const ConfidenceBars = ({ confidence }: ConfidenceBarsProps) => {
  const { t } = useTranslation();
  return (
    <TooltipProvider>
      <Tooltip>
        <TooltipTrigger asChild>
          <span role="img" aria-label={t(`confidence.${confidence}`)} className="inline-flex cursor-help items-end">
            <ConfidenceGlyph confidence={confidence} />
          </span>
        </TooltipTrigger>
        <TooltipContent className="max-w-56 text-xs leading-relaxed">
          {t(`confidence.${confidence}`)}
        </TooltipContent>
      </Tooltip>
    </TooltipProvider>
  );
};

export default ConfidenceBars;
