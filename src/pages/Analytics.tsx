import DashboardLayout from '@/components/layout/DashboardLayout';
import CarSearch from '@/components/dashboard/CarSearch';
import { BarChart3 } from 'lucide-react';

const Analytics = () => {
  return (
    <DashboardLayout>
      <div className="max-w-7xl mx-auto">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 animate-fade-in">
          <div>
            <h1 className="text-3xl font-bold text-foreground">Advanced Analytics</h1>
            <p className="text-muted-foreground mt-1">
              Search for a vehicle to see detailed analytics
            </p>
          </div>
          <CarSearch />
        </div>

        <div className="mt-12 flex flex-col items-center justify-center card-glass p-12">
          <div className="w-16 h-16 rounded-2xl bg-primary/10 border border-primary/20 flex items-center justify-center mb-6">
            <BarChart3 className="w-8 h-8 text-primary" />
          </div>
          <h2 className="text-xl font-semibold text-foreground mb-2">Search for a Vehicle</h2>
          <p className="text-muted-foreground text-center max-w-md">
            Use the search bar above to find a specific make, model and generation
            to view detailed analytics including pricing, velocity and trend data.
          </p>
        </div>
      </div>
    </DashboardLayout>
  );
};

export default Analytics;
