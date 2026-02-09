import { useParams, Link } from 'react-router-dom';
import DashboardLayout from '@/components/layout/DashboardLayout';
import CarSearch from '@/components/dashboard/CarSearch';
import { useCarDetail } from '@/hooks/useDashboard';
import { Skeleton } from '@/components/ui/skeleton';
import { ArrowLeft, Fuel, Gauge, TrendingUp, Calendar } from 'lucide-react';
import {
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  LineChart, Line, Legend,
} from 'recharts';

const AnalyticsDetail = () => {
  const { make = '', model = '', generation = '' } = useParams();
  const { data, isLoading, error } = useCarDetail(make, model, generation);

  const title = `${decodeURIComponent(make)} ${decodeURIComponent(model)} – ${decodeURIComponent(generation)}`;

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
