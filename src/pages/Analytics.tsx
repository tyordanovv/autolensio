import DashboardLayout from '@/components/layout/DashboardLayout';
import { BarChart3, Construction } from 'lucide-react';

const Analytics = () => {
  return (
    <DashboardLayout>
      <div className="max-w-7xl mx-auto">
        <div className="animate-fade-in">
          <h1 className="text-3xl font-bold text-foreground">Advanced Analytics</h1>
          <p className="text-muted-foreground mt-1">
            Deep dive into your sales data and market trends
          </p>
        </div>

        <div className="mt-12 flex flex-col items-center justify-center card-glass p-12">
          <div className="w-16 h-16 rounded-2xl bg-primary/10 border border-primary/20 flex items-center justify-center mb-6">
            <Construction className="w-8 h-8 text-primary" />
          </div>
          <h2 className="text-xl font-semibold text-foreground mb-2">Coming Soon</h2>
          <p className="text-muted-foreground text-center max-w-md">
            Advanced analytics features including trend analysis, market comparisons,
            and predictive insights are currently in development.
          </p>
        </div>
      </div>
    </DashboardLayout>
  );
};

export default Analytics;
