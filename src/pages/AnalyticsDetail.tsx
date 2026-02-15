import { useState, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import DashboardLayout from '@/components/layout/DashboardLayout';
import CarSearch from '@/components/dashboard/CarSearch';
import { useCarDetail } from '@/hooks/useDashboard';
import { CarDetailFilters } from '@/services/dashboardApi';
import { Skeleton } from '@/components/ui/skeleton';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { ArrowLeft, Fuel, Gauge, TrendingUp, Calendar, SlidersHorizontal, X } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  LineChart, Line, Legend,
} from 'recharts';

const FUEL_OPTIONS = ['petrol', 'diesel', 'lpg', 'electric', 'hybrid'];

const extractLeadingNumber = (s: string): number => {
  const m = s.match(/[\d,.]+/);
  return m ? parseFloat(m[0].replace(/,/g, '')) : 0;
};

const AnalyticsDetail = () => {
  const { t } = useTranslation();
  const { make = '', model = '', generation = '' } = useParams();
  const [filters, setFilters] = useState<CarDetailFilters>({});
  const [draft, setDraft] = useState<CarDetailFilters>({});

  const { data, isLoading, error } = useCarDetail(make, model, generation, filters);

  const title = `${decodeURIComponent(make)} ${decodeURIComponent(model)} – ${decodeURIComponent(generation)}`;

  const applyFilters = useCallback(() => {
    setFilters({ ...draft });
  }, [draft]);

  const clearFilters = useCallback(() => {
    setDraft({});
    setFilters({});
  }, []);

  const hasActiveFilters = Object.values(filters).some(v => v != null && v !== '');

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
          <CarSearch />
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
                    <SelectItem key={f} value={f} className="capitalize">{f}</SelectItem>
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
                    {data.fuelGearboxStats.map((s, i) => (
                      <tr key={i} className="border-b border-border/50 hover:bg-accent/5 transition-colors">
                        <td className="py-2 sm:py-3 px-3 sm:px-4 text-foreground capitalize">{s.fuelType}</td>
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
                <div className="flex items-center gap-2 mb-4 sm:mb-6">
                  <TrendingUp className="w-5 h-5 text-primary" />
                  <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.velocityByPrice')}</h2>
                </div>
                <ResponsiveContainer width="100%" height={250}>
                  <BarChart data={[...data.velocityByPrice].sort((a, b) => extractLeadingNumber(a.priceBucket) - extractLeadingNumber(b.priceBucket))}>
                    <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                    <XAxis dataKey="priceBucket" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                    <YAxis yAxisId="left" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                    <YAxis yAxisId="right" orientation="right" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                    <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                    <Legend wrapperStyle={{ fontSize: 11 }} />
                    <Bar yAxisId="left" dataKey="soldUnits" name={t('analyticsDetail.soldUnits')} fill="hsl(199 89% 48%)" radius={[4, 4, 0, 0]} />
                    <Bar yAxisId="right" dataKey="avgDaysToSell" name={t('analyticsDetail.avgDays')} fill="hsl(199 89% 38% / 0.5)" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>

              {/* Velocity by Mileage */}
              <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '200ms' }}>
                <div className="flex items-center gap-2 mb-4 sm:mb-6">
                  <Gauge className="w-5 h-5 text-primary" />
                  <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.velocityByMileage')}</h2>
                </div>
                <ResponsiveContainer width="100%" height={250}>
                  <BarChart data={[...data.velocityByMileage].sort((a, b) => extractLeadingNumber(a.mileageRange) - extractLeadingNumber(b.mileageRange))}>
                    <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                    <XAxis dataKey="mileageRange" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                    <YAxis yAxisId="left" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                    <YAxis yAxisId="right" orientation="right" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                    <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                    <Legend wrapperStyle={{ fontSize: 11 }} />
                    <Bar yAxisId="left" dataKey="soldUnits" name={t('analyticsDetail.soldUnits')} fill="hsl(199 89% 48%)" radius={[4, 4, 0, 0]} />
                    <Bar yAxisId="right" dataKey="avgDaysToSell" name={t('analyticsDetail.avgDays')} fill="hsl(199 89% 38% / 0.5)" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            {/* Sold Units Trend */}
            <div className="card-glass p-4 sm:p-6 animate-fade-in" style={{ animationDelay: '300ms' }}>
              <div className="flex items-center gap-2 mb-4 sm:mb-6">
                <Calendar className="w-5 h-5 text-primary" />
                <h2 className="text-base sm:text-lg font-semibold text-foreground">{t('analyticsDetail.soldUnitsTrend')}</h2>
              </div>
              <ResponsiveContainer width="100%" height={250}>
                <LineChart data={data.soldUnitsTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                  <XAxis dataKey="date" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} angle={-45} textAnchor="end" height={60} />
                  <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 10 }} width={35} />
                  <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                  <Line type="monotone" dataKey="soldUnits" name={t('analyticsDetail.soldUnits')} stroke="hsl(199 89% 48%)" strokeWidth={2} dot={false} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          </>
        )}
      </div>
    </DashboardLayout>
  );
};

export default AnalyticsDetail;