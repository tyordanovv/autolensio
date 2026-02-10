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
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  LineChart, Line, Legend,
} from 'recharts';

const FUEL_OPTIONS = ['petrol', 'diesel', 'lpg', 'electric', 'hybrid'];

const AnalyticsDetail = () => {
  const { make = '', model = '', generation = '' } = useParams();
  const [filters, setFilters] = useState<CarDetailFilters>({});
  const [draft, setDraft] = useState<CarDetailFilters>({});
  const [showFilters, setShowFilters] = useState(false);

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
      <div className="max-w-7xl mx-auto space-y-8">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 animate-fade-in">
          <div>
            <Link to="/" className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground mb-2 transition-colors">
              <ArrowLeft className="w-4 h-4" /> Back to Dashboard
            </Link>
            <h1 className="text-3xl font-bold text-foreground">{title}</h1>
            {data && (
              <p className="text-muted-foreground mt-1">
                {data.startYear}–{data.endYear ?? 'present'}
              </p>
            )}
          </div>
          <CarSearch />
        </div>

        {/* Filters */}
        <div className="card-glass p-4 animate-fade-in">
          <div className="flex items-center justify-between mb-3">
            <button
              onClick={() => setShowFilters(!showFilters)}
              className="inline-flex items-center gap-2 text-sm font-medium text-foreground hover:text-primary transition-colors"
            >
              <SlidersHorizontal className="w-4 h-4" />
              Filters
              {hasActiveFilters && (
                <span className="ml-1 px-1.5 py-0.5 text-xs rounded-full bg-primary text-primary-foreground">
                  Active
                </span>
              )}
            </button>
            {hasActiveFilters && (
              <button onClick={clearFilters} className="text-xs text-muted-foreground hover:text-foreground flex items-center gap-1 transition-colors">
                <X className="w-3 h-3" /> Clear all
              </button>
            )}
          </div>

          {showFilters && (
            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-6 gap-3 pt-3 border-t border-border">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Min PS</label>
                <Input
                  type="number"
                  placeholder="e.g. 100"
                  value={draft.minPs ?? ''}
                  onChange={e => setDraft(d => ({ ...d, minPs: e.target.value ? Number(e.target.value) : undefined }))}
                  className="h-9 text-sm"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Max PS</label>
                <Input
                  type="number"
                  placeholder="e.g. 300"
                  value={draft.maxPs ?? ''}
                  onChange={e => setDraft(d => ({ ...d, maxPs: e.target.value ? Number(e.target.value) : undefined }))}
                  className="h-9 text-sm"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Min Year</label>
                <Input
                  type="number"
                  placeholder="e.g. 2015"
                  value={draft.minYear ?? ''}
                  onChange={e => setDraft(d => ({ ...d, minYear: e.target.value ? Number(e.target.value) : undefined }))}
                  className="h-9 text-sm"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Max Year</label>
                <Input
                  type="number"
                  placeholder="e.g. 2023"
                  value={draft.maxYear ?? ''}
                  onChange={e => setDraft(d => ({ ...d, maxYear: e.target.value ? Number(e.target.value) : undefined }))}
                  className="h-9 text-sm"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Fuel Type</label>
                <Select
                  value={draft.fuel ?? 'all'}
                  onValueChange={v => setDraft(d => ({ ...d, fuel: v === 'all' ? undefined : v }))}
                >
                  <SelectTrigger className="h-9 text-sm">
                    <SelectValue placeholder="All" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="all">All</SelectItem>
                    {FUEL_OPTIONS.map(f => (
                      <SelectItem key={f} value={f} className="capitalize">{f}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="flex items-end">
                <Button onClick={applyFilters} size="sm" className="w-full h-9">
                  Apply
                </Button>
              </div>
            </div>
          )}
        </div>

        {error && (
          <div className="text-center py-12">
            <p className="text-destructive text-lg">Failed to load data</p>
            <p className="text-muted-foreground mt-2">{error.message}</p>
          </div>
        )}

        {isLoading && (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            {[...Array(4)].map((_, i) => (
              <div key={i} className="card-glass p-6">
                <Skeleton className="h-6 w-40 mb-4" />
                <Skeleton className="h-64 w-full" />
              </div>
            ))}
          </div>
        )}

        {data && (
          <>
            {/* Fuel & Gearbox Stats */}
            <div className="card-glass p-6 animate-fade-in">
              <div className="flex items-center gap-2 mb-6">
                <Fuel className="w-5 h-5 text-primary" />
                <h2 className="text-lg font-semibold text-foreground">Fuel & Gearbox Stats</h2>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="border-b border-border">
                      <th className="text-left py-3 px-4 text-muted-foreground font-medium">Fuel</th>
                      <th className="text-left py-3 px-4 text-muted-foreground font-medium">Gearbox</th>
                      <th className="text-right py-3 px-4 text-muted-foreground font-medium">Listings</th>
                      <th className="text-right py-3 px-4 text-muted-foreground font-medium">Avg Price</th>
                      <th className="text-right py-3 px-4 text-muted-foreground font-medium">Avg Days on Market</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.fuelGearboxStats.map((s, i) => (
                      <tr key={i} className="border-b border-border/50 hover:bg-accent/5 transition-colors">
                        <td className="py-3 px-4 text-foreground capitalize">{s.fuelType}</td>
                        <td className="py-3 px-4 text-foreground capitalize">{s.gearbox}</td>
                        <td className="py-3 px-4 text-right text-foreground">{s.listingsCount}</td>
                        <td className="py-3 px-4 text-right text-foreground">€{s.avgPrice.toLocaleString()}</td>
                        <td className="py-3 px-4 text-right text-foreground">{s.avgDaysOnMarket}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              {/* Velocity by Price */}
              <div className="card-glass p-6 animate-fade-in" style={{ animationDelay: '100ms' }}>
                <div className="flex items-center gap-2 mb-6">
                  <TrendingUp className="w-5 h-5 text-primary" />
                  <h2 className="text-lg font-semibold text-foreground">Velocity by Price</h2>
                </div>
                <ResponsiveContainer width="100%" height={300}>
                  <BarChart data={data.velocityByPrice}>
                    <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                    <XAxis dataKey="priceBucket" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} angle={-45} textAnchor="end" height={60} />
                    <YAxis yAxisId="left" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} />
                    <YAxis yAxisId="right" orientation="right" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} />
                    <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                    <Legend />
                    <Bar yAxisId="left" dataKey="soldUnits" name="Sold Units" fill="hsl(199 89% 48%)" radius={[4, 4, 0, 0]} />
                    <Bar yAxisId="right" dataKey="avgDaysToSell" name="Avg Days" fill="hsl(199 89% 38% / 0.5)" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>

              {/* Velocity by Mileage */}
              <div className="card-glass p-6 animate-fade-in" style={{ animationDelay: '200ms' }}>
                <div className="flex items-center gap-2 mb-6">
                  <Gauge className="w-5 h-5 text-primary" />
                  <h2 className="text-lg font-semibold text-foreground">Velocity by Mileage</h2>
                </div>
                <ResponsiveContainer width="100%" height={300}>
                  <BarChart data={data.velocityByMileage}>
                    <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                    <XAxis dataKey="mileageRange" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} angle={-45} textAnchor="end" height={60} />
                    <YAxis yAxisId="left" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} />
                    <YAxis yAxisId="right" orientation="right" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} />
                    <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                    <Legend />
                    <Bar yAxisId="left" dataKey="soldUnits" name="Sold Units" fill="hsl(199 89% 48%)" radius={[4, 4, 0, 0]} />
                    <Bar yAxisId="right" dataKey="avgDaysToSell" name="Avg Days" fill="hsl(199 89% 38% / 0.5)" radius={[4, 4, 0, 0]} />
                  </BarChart>
                </ResponsiveContainer>
              </div>
            </div>

            {/* Sold Units Trend */}
            <div className="card-glass p-6 animate-fade-in" style={{ animationDelay: '300ms' }}>
              <div className="flex items-center gap-2 mb-6">
                <Calendar className="w-5 h-5 text-primary" />
                <h2 className="text-lg font-semibold text-foreground">Sold Units Trend</h2>
              </div>
              <ResponsiveContainer width="100%" height={300}>
                <LineChart data={data.soldUnitsTrend}>
                  <CartesianGrid strokeDasharray="3 3" stroke="hsl(217 33% 17%)" />
                  <XAxis dataKey="date" tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} angle={-45} textAnchor="end" height={60} />
                  <YAxis tick={{ fill: 'hsl(215 20% 55%)', fontSize: 11 }} />
                  <Tooltip contentStyle={{ backgroundColor: 'hsl(222 47% 8%)', border: '1px solid hsl(217 33% 17%)', borderRadius: '8px', color: 'hsl(210 40% 98%)' }} />
                  <Line type="monotone" dataKey="soldUnits" name="Sold Units" stroke="hsl(199 89% 48%)" strokeWidth={2} dot={false} />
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