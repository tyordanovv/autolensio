import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { ArrowRight, Radar } from 'lucide-react';
import type { ModelSignal } from '@/types/market';
import { depthKey } from '@/lib/marketSignals';

interface OpenCar {
  make: string;
  model: string;
}

/**
 * One line above the garage grid: how many of the dealer's cars still on the market are of
 * saturated or thin-supply models. Context only — it changes no verdict, and it is hidden when
 * neither count applies.
 */
export const GarageMarketContext = ({ cars, depth }: { cars: OpenCar[]; depth: Map<string, ModelSignal> }) => {
  const { t } = useTranslation();
  let saturated = 0;
  let thin = 0;
  cars.forEach(car => {
    const tier = depth.get(depthKey(car.make, car.model))?.depthTier;
    if (tier === 'SATURATED') saturated++;
    if (tier === 'THIN') thin++;
  });
  if (saturated === 0 && thin === 0) return null;

  return (
    <div className="card-glass px-4 py-3 flex flex-col sm:flex-row sm:items-center gap-2 sm:gap-4 text-sm">
      <Radar className="w-5 h-5 text-primary shrink-0 hidden sm:block" aria-hidden />
      <div className="flex-1 space-y-0.5">
        {saturated > 0 && <p className="text-foreground">{t('garageMarket.saturated', { count: saturated })}</p>}
        {thin > 0 && <p className="text-foreground">{t('garageMarket.thin', { count: thin })}</p>}
      </div>
      <Link to="/market-signals" className="inline-flex items-center gap-1 text-xs text-primary hover:underline shrink-0">
        {t('garageMarket.link')} <ArrowRight className="w-3 h-3" aria-hidden />
      </Link>
    </div>
  );
};
