import { Confidence } from '@/types/dashboard';
import { Tooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import { useTranslation } from 'react-i18next';

const COLOR: Record<Confidence, string> = {
  GREEN: 'bg-green-500',
  AMBER: 'bg-yellow-500',
  RED: 'bg-red-500',
};

interface ConfidenceDotProps {
  confidence: Confidence;
}

/**
 * How much to trust the number next to it — said qualitatively, not as a sample size. The
 * tooltip used to read "based on 42 sold cars", which invited the reader to second-guess the
 * figure by eyeballing the count. The dot already carries that judgement; the count only
 * added doubt without telling anyone what to do about it.
 */
const ConfidenceDot = ({ confidence }: ConfidenceDotProps) => {
  const { t } = useTranslation();
  return (
    <TooltipProvider>
      <Tooltip>
        <TooltipTrigger asChild>
          <span className={`inline-block w-2.5 h-2.5 rounded-full cursor-help ${COLOR[confidence]}`} />
        </TooltipTrigger>
        <TooltipContent className="max-w-56 text-xs leading-relaxed">
          {t(`confidence.${confidence}`)}
        </TooltipContent>
      </Tooltip>
    </TooltipProvider>
  );
};

export default ConfidenceDot;
