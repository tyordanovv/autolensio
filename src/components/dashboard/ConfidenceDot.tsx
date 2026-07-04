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
  soldCount: number;
}

const ConfidenceDot = ({ confidence, soldCount }: ConfidenceDotProps) => {
  const { t } = useTranslation();
  return (
    <TooltipProvider>
      <Tooltip>
        <TooltipTrigger asChild>
          <span className={`inline-block w-2.5 h-2.5 rounded-full cursor-help ${COLOR[confidence]}`} />
        </TooltipTrigger>
        <TooltipContent className="text-xs">
          {t('stats.confidenceTooltip', { soldCount })}
        </TooltipContent>
      </Tooltip>
    </TooltipProvider>
  );
};

export default ConfidenceDot;
