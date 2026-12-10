import { useParams, Link } from 'react-router-dom';
import { useAuth } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { 
  Car, 
  LogOut, 
  ArrowLeft, 
  Gauge, 
  Fuel, 
  MapPin,
  Clock,
  Calendar
} from 'lucide-react';

const Details = () => {
  const { id } = useParams<{ id: string }>();
  const { user, logout } = useAuth();

  // Mock vehicle data
  const vehicle = {
    id,
    name: `Vehicle ${id}`,
    model: '2024 Tesla Model 3',
    plate: 'ABC-1234',
    status: 'Active',
    lastTrip: '2 hours ago',
    totalDistance: '12,450 km',
    efficiency: '34 mpg',
    fuelLevel: '78%',
    location: 'San Francisco, CA',
  };

  return (
    <div className="min-h-screen bg-background">
      {/* Header */}
      <header className="border-b border-border bg-card/50 backdrop-blur-sm sticky top-0 z-10">
        <div className="container mx-auto px-4 h-16 flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-primary/10 border border-primary/20 flex items-center justify-center">
              <Car className="w-5 h-5 text-primary" />
            </div>
            <span className="font-semibold text-foreground">Car Analytics</span>
          </div>
          
          <div className="flex items-center gap-4">
            <span className="text-sm text-muted-foreground hidden sm:block">
              {user?.email}
            </span>
            <Button
              variant="ghost"
              size="sm"
              onClick={logout}
              className="text-muted-foreground hover:text-foreground"
            >
              <LogOut className="w-4 h-4 mr-2" />
              Logout
            </Button>
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="container mx-auto px-4 py-8">
        {/* Back Button */}
        <Link
          to="/"
          className="inline-flex items-center gap-2 text-muted-foreground hover:text-foreground transition-colors mb-6"
        >
          <ArrowLeft className="w-4 h-4" />
          Back to Dashboard
        </Link>

        {/* Vehicle Header */}
        <div className="card-glass p-6 mb-6 animate-fade-in">
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
            <div>
              <h1 className="text-2xl font-bold text-foreground">{vehicle.name}</h1>
              <p className="text-muted-foreground">{vehicle.model}</p>
            </div>
            <div className="flex items-center gap-2">
              <span className="px-3 py-1 rounded-full bg-primary/10 text-primary text-sm font-medium">
                {vehicle.status}
              </span>
              <span className="text-sm text-muted-foreground">
                Plate: {vehicle.plate}
              </span>
            </div>
          </div>
        </div>

        {/* Stats Grid */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 mb-6">
          <div className="card-glass p-5 animate-fade-in" style={{ animationDelay: '100ms' }}>
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-lg bg-primary/10 flex items-center justify-center">
                <Gauge className="w-5 h-5 text-primary" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Total Distance</p>
                <p className="text-lg font-semibold text-foreground">{vehicle.totalDistance}</p>
              </div>
            </div>
          </div>

          <div className="card-glass p-5 animate-fade-in" style={{ animationDelay: '200ms' }}>
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-lg bg-primary/10 flex items-center justify-center">
                <Fuel className="w-5 h-5 text-primary" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Fuel Level</p>
                <p className="text-lg font-semibold text-foreground">{vehicle.fuelLevel}</p>
              </div>
            </div>
          </div>

          <div className="card-glass p-5 animate-fade-in" style={{ animationDelay: '300ms' }}>
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-lg bg-primary/10 flex items-center justify-center">
                <MapPin className="w-5 h-5 text-primary" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Location</p>
                <p className="text-lg font-semibold text-foreground">{vehicle.location}</p>
              </div>
            </div>
          </div>

          <div className="card-glass p-5 animate-fade-in" style={{ animationDelay: '400ms' }}>
            <div className="flex items-center gap-3">
              <div className="w-10 h-10 rounded-lg bg-primary/10 flex items-center justify-center">
                <Clock className="w-5 h-5 text-primary" />
              </div>
              <div>
                <p className="text-xs text-muted-foreground">Last Trip</p>
                <p className="text-lg font-semibold text-foreground">{vehicle.lastTrip}</p>
              </div>
            </div>
          </div>
        </div>

        {/* Activity Section */}
        <div className="card-glass p-6 animate-fade-in" style={{ animationDelay: '500ms' }}>
          <h2 className="text-lg font-semibold text-foreground mb-4 flex items-center gap-2">
            <Calendar className="w-5 h-5 text-primary" />
            Recent Activity
          </h2>
          <div className="space-y-4">
            {[1, 2, 3].map((_, index) => (
              <div
                key={index}
                className="flex items-center justify-between p-4 rounded-lg bg-secondary/30"
              >
                <div className="flex items-center gap-4">
                  <div className="w-2 h-2 rounded-full bg-primary" />
                  <div>
                    <p className="text-sm font-medium text-foreground">
                      Trip completed - Downtown to Airport
                    </p>
                    <p className="text-xs text-muted-foreground">
                      {index === 0 ? '2 hours ago' : index === 1 ? 'Yesterday' : '2 days ago'}
                    </p>
                  </div>
                </div>
                <span className="text-sm text-muted-foreground">24.5 km</span>
              </div>
            ))}
          </div>
        </div>
      </main>
    </div>
  );
};

export default Details;
