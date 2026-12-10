import { Menu } from 'lucide-react';
import { matchPath, useLocation } from 'react-router-dom';
import { SidebarProvider, useSidebar } from '@/components/ui/sidebar';
import { Button } from '@/components/ui/button';
import { AppSidebar } from './AppSidebar';
import { DashboardFooter } from './DashboardFooter';
import { OnboardingProvider } from '@/contexts/OnboardingContext';
import { useTranslation } from 'react-i18next';

interface DashboardLayoutProps {
  children: React.ReactNode;
}

// The header names the page you are actually on, reusing the sidebar's own
// labels so the top bar and the highlighted nav entry always read the same.
const PAGE_TITLES: [pattern: string, key: string][] = [
  ['/', 'nav.overview'],
  ['/analytics', 'nav.advancedAnalytics'],
  ['/analytics/:make/:model/:generation', 'nav.analyticsDetail'],
  ['/details/:id', 'nav.carDetails'],
  ['/saved-configs', 'nav.savedConfigs'],
  ['/garage', 'nav.garage'],
  ['/market-signals', 'nav.marketSignals'],
  ['/profile', 'nav.profile'],
];

const DashboardHeader = () => {
  const { t } = useTranslation();
  const { toggleSidebar } = useSidebar();
  const { pathname } = useLocation();

  const match = PAGE_TITLES.find(([pattern]) => matchPath(pattern, pathname));

  return (
    <header className="h-14 border-b border-border bg-card/50 backdrop-blur-sm sticky top-0 z-10 flex items-center px-3 sm:px-4">
      <Button
        variant="ghost"
        size="icon"
        onClick={toggleSidebar}
        aria-label={t('nav.toggleMenu')}
        className="mr-3 h-9 w-9 shrink-0 sm:mr-4"
      >
        <Menu className="h-5 w-5" />
      </Button>
      <h1 className="text-base sm:text-lg font-semibold text-foreground truncate">
        {t(match ? match[1] : 'nav.appName')}
      </h1>
    </header>
  );
};

const DashboardLayout = ({ children }: DashboardLayoutProps) => {
  return (
    <OnboardingProvider>
      <SidebarProvider>
        <div className="min-h-screen flex w-full bg-background">
          <AppSidebar />
          <div className="flex-1 flex flex-col min-w-0">
            <DashboardHeader />

            {/* Main content */}
            <main className="flex-1 p-3 sm:p-6">
              {children}
            </main>

            <DashboardFooter />
          </div>
        </div>
      </SidebarProvider>
    </OnboardingProvider>
  );
};

export default DashboardLayout;
