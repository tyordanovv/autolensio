import { useState, useCallback } from 'react';
import { useParams, Link, useNavigate, useLocation } from 'react-router-dom';
import DashboardLayout from '@/components/layout/DashboardLayout';
import CarPicker from '@/components/dashboard/CarPicker';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { useCarDetail, useCreateAnalyticsConfiguration } from '@/hooks/useDashboard';
import { CarDetailFilters } from '@/services/dashboardApi';
import { Skeleton } from '@/components/ui/skeleton';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { ArrowLeft, Fuel, Gauge, TrendingUp, Calendar, SlidersHorizontal, X, RefreshCw, HelpCircle, Bookmark } from 'lucide-react';
import { toast } from 'sonner';
import { useTranslation } from 'react-i18next';
import { Tooltip as UITooltip, TooltipContent, TooltipProvider, TooltipTrigger } from '@/components/ui/tooltip';
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  AreaChart, Area, ReferenceLine,
} from 'recharts';

const FUEL_OPTIONS = ['petrol', 'diesel', 'lpg', 'electric', 'hybrid'];

const InfoTooltip = ({ content }: { content: string }) => (
  <TooltipProvider>
    <UITooltip>
      <TooltipTrigger asChild>
        <HelpCircle className="w-4 h-4 text-muted-foreground/50 hover:text-muted-foreground cursor-help shrink-0 transition-colors" />
      </TooltipTrigger>
      <TooltipContent className="max-w-64 text-xs leading-relaxed">
        {content}
      </TooltipContent>
    </UITooltip>
  </TooltipProvider>
);

const extractLeadingNumber = (s: string): number => {
  const m = s.match(/[\d,.]+/);
  return m ? parseFloat(m[0].replace(/,/g, '')) : 0;
};

const AnalyticsDetail = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const location = useLocation();
  const { make = '', model = '', generation = '' } = useParams();

  const stateFilters = (location.state as { filters?: CarDetailFilters } | null)?.filters ?? {};
  const [filters, setFilters] = useState<CarDetailFilters>(stateFilters);
  const [draft, setDraft] = useState<CarDetailFilters>(stateFilters);
  const [switchOpen, setSwitchOpen] = useState(false);
  const [saveOpen, setSaveOpen] = useState(false);
  const [configName, setConfigName] = useState('');
  const createConfig = useCreateAnalyticsConfiguration();

  const { data, isLoading, error } = useCarDetail(make, model, generation, filters);

  const title = `${decodeURIComponent(make)} ${decodeURIComponent(model)} – ${decodeURIComponent(generation)}`;

  const applyFilters = useCallback(() => {
    setFilters({ ...draft });
  }, [draft]);

  const clearFilters = useCallback(() => {
    setDraft({});
    setFilters({});
  }, []);

  const handleSaveConfig = async () => {
    if (!configName.trim()) return;
    try {
      await createConfig.mutateAsync({
        configurationName: configName.trim(),
        make: decodeURIComponent(make),
        model: decodeURIComponent(model),
        generation: decodeURIComponent(generation),
        ...filters,
      });
      toast.success(t('savedConfigs.savedSuccess'));
      setSaveOpen(false);
      setConfigName('');
    } catch {
      toast.error(t('savedConfigs.failedToSave'));
    }
  };

  const hasActiveFilters = Object.values(filters).some(v => v != null && v !== '');

  const filteredVelocityByPrice = data
    ? [...data.velocityByPrice]
        .filter(d => d.soldUnits >= 5)
        .sort((a, b) => extractLeadingNumber(a.priceBucket) - extractLeadingNumber(b.priceBucket))
    : [];

  const filteredVelocityByMileage = data
    ? [...data.velocityByMileage]
        .filter(d => d.soldUnits >= 5)
        .sort((a, b) => extractLeadingNumber(a.mileageRange) - extractLeadingNumber(b.mileageRange))
    : [];

  const bestPriceBucket = filteredVelocityByPrice.length
    ? [...filteredVelocityByPrice].sort((a, b) => a.avgDaysToSell - b.avgDaysToSell)[0].priceBucket
    : null;

  const bestMileageBucket = filteredVelocityByMileage.length
    ? [...filteredVelocityByMileage].sort((a, b) => a.avgDaysToSell - b.avgDaysToSell)[0].mileageRange
    : null;

  const avgSoldUnits = data?.soldUnitsTrend.length
    ? Math.round(data.soldUnitsTrend.reduce((s, d) => s + d.soldUnits, 0) / data.soldUnitsTrend.length)
    : 0;

  const trendDir = (() => {
    const trend = data?.soldUnitsTrend ?? [];
    if (trend.length < 6) return 'stable' as const;
    const last3 = trend.slice(-3).reduce((s, d) => s + d.soldUnits, 0) / 3;
    const prev3 = trend.slice(-6, -3).reduce((s, d) => s + d.soldUnits, 0) / 3;
    if (prev3 === 0) return 'stable' as const;
    if (last3 > prev3 * 1.05) return 'up' as const;
    if (last3 < prev3 * 0.95) return 'down' as const;
    return 'stable' as const;
  })();

  return (
    <DashboardLayout>
      <div className="max-w-7xl mx-auto space-y-6 sm:space-y-8">
        <div className="flex flex-col gap-4 animate-fade-in">
          <div>
            <Link to="/" className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground mb-2 transition-colors">
              <ArrowLeft className="w-4 h-4" /> {t('analytics.backToDashboard')}
            </Link>
            <h1 className="text-2xl sm:text-3xl font-bold text-foreground">{title}</h1>
            {data && (
              <p className="text-muted-foreground mt-1">
                {data.startYear}–{data.endYear ?? t('common.present')}
              </p>
            )}
          </div>
          <div className="flex items-center gap-3">
            <Button
              variant="outline"
              size="sm"
              onClick={() => setSwitchOpen(true)}
              className="h-9 px-4 bg-background/50 border-border/60 hover:bg-accent/10"
            >
              <RefreshCw className="w-4 h-4 mr-2" />
              {t('carPicker.switchCar')}
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() => setSaveOpen(true)}
              className="h-9 px-4 bg-background/50 border-border/60 hover:bg-accent/10"
            >
              <Bookmark className="w-4 h-4 mr-2" />
              {t('savedConfigs.saveConfig')}
            </Button>
          </div>
          <Dialog open={saveOpen} onOpenChange={setSaveOpen}>
            <DialogContent className="max-w-sm">
              <DialogHeader>
                <DialogTitle>{t('savedConfigs.saveConfigTitle')}</DialogTitle>
              </DialogHeader>
              <div className="pt-2 space-y-3">
                <div className="space-y-1.5">
                  <label className="text-sm font-medium">{t('savedConfigs.configName')}</label>
                  <Input
                    placeholder={t('savedConfigs.configNamePlaceholder')}
                    value={configName}
                    onChange={e => setConfigName(e.target.value)}
                    onKeyDown={e => e.key === 'Enter' && handleSaveConfig()}
                    autoFocus
                  />
                </div>
                <div className="flex justify-end gap-2 pt-1">
                  <Button variant="outline" size="sm" onClick={() => setSaveOpen(false)}>
                    {t('savedConfigs.cancel')}
                  </Button>
                  <Button
                    size="sm"
                    onClick={handleSaveConfig}
                    disabled={!configName.trim() || createConfig.isPending}
                  >
                    {createConfig.isPending ? t('savedConfigs.saving') : t('savedConfigs.save')}
                  </Button>
                </div>
              </div>
            </DialogContent>
          </Dialog>
          <Dialog open={switchOpen} onOpenChange={setSwitchOpen}>
            <DialogContent className="max-w-3xl">
              <DialogHeader>
                <DialogTitle>{t('carPicker.switchCar')}</DialogTitle>
              </DialogHeader>
              <div className="pt-2">
                <CarPicker
                  defaultMake={decodeURIComponent(make)}
                  defaultModel={decodeURIComponent(model)}
                  defaultGeneration={decodeURIComponent(generation)}
                  onSelect={(m, mod, gen) => {
                    setSwitchOpen(false);
                    navigate(`/analytics/${encodeURIComponent(m)}/${encodeURIComponent(mod)}/${encodeURIComponent(gen)}`);
                  }}
                />
              </div>
            </DialogContent>
          </Dialog>
        </div>

        {/* Filters — always visible */}
        <div className="card-glass p-4 sm:p-6 animate-fade-in">
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center gap-2">
              <SlidersHorizontal className="w-5 h-5 text-primary" />
              <h2 className="text-base sm:text-lg font-semibold text-foreground">
                {t('analyticsDetail.filters')}
              </h2>
              {hasActiveFilters && (
                <span className="px-2 py-0.5 text-xs rounded-full bg-primary/15 text-primary border border-primary/25 font-medium">
                  {t('analyticsDetail.active')}
                </span>
              )}
            </div>
            {hasActiveFilters && (
              <button onClick={clearFilters} className="text-xs text-muted-foreground hover:text-foreground flex items-center gap-1 transition-colors">
                <X className="w-3 h-3" /> {t('analyticsDetail.clearAll')}
              </button>
            )}
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-7 gap-3 sm:gap-4">
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.minPs')}</label>
              <Input type="number" placeholder="100" value={draft.minPs ?? ''} onChange={e => setDraft(d => ({ ...d, minPs: e.target.value ? Number(e.target.value) : undefined }))} className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary" />
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.maxPs')}</label>
              <Input type="number" placeholder="300" value={draft.maxPs ?? ''} onChange={e => setDraft(d => ({ ...d, maxPs: e.target.value ? Number(e.target.value) : undefined }))} className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary" />
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.minYear')}</label>
              <Input type="number" placeholder="2015" value={draft.minYear ?? ''} onChange={e => setDraft(d => ({ ...d, minYear: e.target.value ? Number(e.target.value) : undefined }))} className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary" />
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.maxYear')}</label>
              <Input type="number" placeholder="2023" value={draft.maxYear ?? ''} onChange={e => setDraft(d => ({ ...d, maxYear: e.target.value ? Number(e.target.value) : undefined }))} className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary" />
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.minKm')}</label>
              <Input type="number" placeholder="0" value={draft.minKm ?? ''} onChange={e => setDraft(d => ({ ...d, minKm: e.target.value ? Number(e.target.value) : undefined }))} className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary" />
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.maxKm')}</label>
              <Input type="number" placeholder="300000" value={draft.maxKm ?? ''} onChange={e => setDraft(d => ({ ...d, maxKm: e.target.value ? Number(e.target.value) : undefined }))} className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary" />
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">{t('analyticsDetail.fuelType')}</label>
              <Select value={draft.fuel ?? 'all'} onValueChange={v => setDraft(d => ({ ...d, fuel: v === 'all' ? undefined : v }))}>
                <SelectTrigger className="h-10 text-sm bg-background/50 border-border/60 focus:border-primary">
                  <SelectValue placeholder={t('analyticsDetail.all')} />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">{t('analyticsDetail.all')}</SelectItem>
                  {FUEL_OPTIONS.map(f => (
                    <SelectItem key={f} value={f}>{t(`fuel.${f}`)}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <div className="flex justify-end mt-4 pt-3 border-t border-border/40">
            <Button onClick={applyFilters} size="sm" className="px-6 h-9">{t('analyticsDetail.apply')}</Button>
          </div>
        </div>

        {error && (
          <div className="text-center py-12">
            <p className="text-destructive text-lg">{t('analyticsDetail.failedToLoad')}</p>
            <p className="text-muted-foreground mt-2">{error.message}</p>
          </div>
        )}

        {isLoading && (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 sm:gap-6">
            {[...Array(4)].map((_, i) => (
              <div key={i} className="card-glass p-4 sm:p-6">
                <Skeleton className="h-6 w-40 mb-4" />
                <Skeleton className="h-48 sm:h-64 w-full" />
              </div>
            ))}
          </div>
        )}

        {data && (
          <>
            {/* Fuel & Gearbox Stats */}
            <div className="card-glass p-4 sm:p-6 animate-fade-in">
              <div className="flex items-center gap-2 mb-4 sm:mb-6">
                <Fuel className="w-5 h-5 text-primary" />
                <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.fuelGearboxStats')}</h2>
              </div>
              <div className="overflow-x-auto -mx-4 sm:mx-0">
                <table className="w-full text-sm min-w-[500px]">
                  <thead>
                    <tr className="border-b border-border">
                      <th className="text-left py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.fuel')}</th>
                      <th className="text-left py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.gearbox')}</th>
                      <th className="text-right py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.listings')}</th>
                      <th className="text-right py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.avgPrice')}</th>
                      <th className="text-right py-2 sm:py-3 px-3 sm:px-4 text-muted-foreground font-medium">{t('analyticsDetail.avgDaysOnMarket')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.fuelGearboxStats.filter(s => s.listingsCount >= 5).map((s, i) => (
                      <tr key={i} className="border-b border-border/50 hover:bg-accent/5 transition-colors">
                        <td className="py-2 sm:py-3 px-3 sm:px-4 text-foreground">{t(`fuel.${s.fuelType?.toLowerCase()}`, { defaultValue: s.fuelType })}</td>
                        <td className="py-2 sm:py-3 px-3 sm:px-4 text-foreground capitalize">{s.gearbox}</td>
                        <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground">{s.listingsCount}</td>
                        <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground">€{s.avgPrice.toLocaleString()}</td>
                        <td className="py-2 sm:py-3 px-3 sm:px-4 text-right text-foreground">{s.avgDaysOnMarket}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 sm:gap-6">
              {/* Velocity by Price */}
              <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '100ms' }}>
                <div className="mb-4 sm:mb-5">
                  <div className="flex items-center gap-2">
                    <TrendingUp className="w-5 h-5 text-primary shrink-0" />
                    <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.velocityByPrice')}</h2>
                    <InfoTooltip content={t('analyticsDetail.velocityByPriceInfo')} />
                    {bestPriceBucket && (
                      <span className="ml-auto text-xs px-2 py-0.5 rounded-full bg-primary/10 text-primary border border-primary/20 font-medium whitespace-nowrap">
                        ★ {bestPriceBucket}
                      </span>
                    )}
                  </div>
                  <p className="text-xs text-muted-foreground mt-1 ml-7">{t('analyticsDetail.velocityByPriceDesc')}</p>
                </div>
                {filteredVelocityByPrice.length === 0 ? (
                  <div className="flex items-center justify-center h-[250px] text-sm text-muted-foreground">
                    {t('analyticsDetail.notEnoughData')}
                  </div>
                ) : (
                  <ResponsiveContainer width="100%" height={250}>
                    <BarChart data={filteredVelocityByPrice}>
                      <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                      <XAxis dataKey="priceBucket" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                      <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                      <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                      <Bar dataKey="avgDaysToSell" name={t('analyticsDetail.avgDays')} fill="hsl(199 89% 48%)" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </div>

              {/* Velocity by Mileage */}
              <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '200ms' }}>
                <div className="mb-4 sm:mb-5">
                  <div className="flex items-center gap-2">
                    <Gauge className="w-5 h-5 text-primary shrink-0" />
                    <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.velocityByMileage')}</h2>
                    <InfoTooltip content={t('analyticsDetail.velocityByMileageInfo')} />
                    {bestMileageBucket && (
                      <span className="ml-auto text-xs px-2 py-0.5 rounded-full bg-primary/10 text-primary border border-primary/20 font-medium whitespace-nowrap">
                        ★ {bestMileageBucket}
                      </span>
                    )}
                  </div>
                  <p className="text-xs text-muted-foreground mt-1 ml-7">{t('analyticsDetail.velocityByMileageDesc')}</p>
                </div>
                {filteredVelocityByMileage.length === 0 ? (
                  <div className="flex items-center justify-center h-[250px] text-sm text-muted-foreground">
                    {t('analyticsDetail.notEnoughData')}
                  </div>
                ) : (
                  <ResponsiveContainer width="100%" height={250}>
                    <BarChart data={filteredVelocityByMileage}>
                      <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                      <XAxis dataKey="mileageRange" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                      <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                      <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                      <Bar dataKey="avgDaysToSell" name={t('analyticsDetail.avgDays')} fill="hsl(199 89% 48%)" radius={[4, 4, 0, 0]} />
                    </BarChart>
                  </ResponsiveContainer>
                )}
              </div>
            </div>

            {/* Sold Units Trend */}
            <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '300ms' }}>
              <div className="mb-4 sm:mb-5">
                <div className="flex items-center gap-2">
                  <Calendar className="w-5 h-5 text-primary shrink-0" />
                  <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.soldUnitsTrend')}</h2>
                  <InfoTooltip content={t('analyticsDetail.soldUnitsTrendInfo')} />
                  {trendDir === 'up' && (
                    <span className="ml-auto flex items-center gap-1 text-xs px-2 py-0.5 rounded-full border font-medium whitespace-nowrap bg-green-500/10 text-green-400 border-green-500/20">
                      <TrendingUp className="w-3 h-3" />
                      {t('analyticsDetail.trend_up')}
                    </span>
                  )}
                </div>
                <p className="text-xs text-muted-foreground mt-1 ml-7">{t('analyticsDetail.soldUnitsTrendDesc')}</p>
              </div>
              <ResponsiveContainer width="100%" height={260}>
                <AreaChart data={data.soldUnitsTrend} margin={{ top: 4, right: 4, left: 0, bottom: 0 }}>
                  <defs>
                    <linearGradient id="soldUnitsFill" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="hsl(199 89% 48%)" stopOpacity={0.3} />
                      <stop offset="95%" stopColor="hsl(199 89% 48%)" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                  <XAxis dataKey="date" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                  <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                  <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                  <ReferenceLine
                    y={avgSoldUnits}
                    stroke="hsl(215 20% 55%)"
                    strokeDasharray="4 4"
                    label={{ value: t('analyticsDetail.avg'), position: 'insideTopRight', fill: 'hsl(215 20% 55%)', fontSize: 10 }}
                  />
                  <Area
                    type="monotone"
                    dataKey="soldUnits"
                    name={t('analyticsDetail.soldUnits')}
                    stroke="hsl(199 89% 48%)"
                    strokeWidth={2}
                    fill="url(#soldUnitsFill)"
                    dot={{ r: 3, fill: 'hsl(199 89% 48%)', strokeWidth: 0 }}
                    activeDot={{ r: 5, fill: 'hsl(199 89% 48%)', stroke: 'hsl(222 47% 8%)', strokeWidth: 2 }}
                  />
                </AreaChart>
              </ResponsiveContainer>
            </div>
          </>
        )}
      </div>
    </DashboardLayout>
  );
};

export default AnalyticsDetail;