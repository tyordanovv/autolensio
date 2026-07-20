import { SidebarProvider, SidebarTrigger } from '@/components/ui/sidebar';
import { AppSidebar } from './AppSidebar';
import { DashboardFooter } from './DashboardFooter';
import { OnboardingProvider } from '@/contexts/OnboardingContext';
import { useTranslation } from 'react-i18next';

interface DashboardLayoutProps {
  children: React.ReactNode;
}

const DashboardLayout = ({ children }: DashboardLayoutProps) => {
  const { t } = useTranslation();

  return (
    <OnboardingProvider>
      <SidebarProvider>
        <div className="min-h-screen flex w-full bg-background">
          <AppSidebar />
          <div className="flex-1 flex flex-col min-w-0">
            {/* Header with trigger */}
            <header className="h-14 border-b border-border bg-card/50 backdrop-blur-sm sticky top-0 z-10 flex items-center px-3 sm:px-4">
              <SidebarTrigger className="mr-3 sm:mr-4" />
              <h1 className="text-base sm:text-lg font-semibold text-foreground truncate">{t('common.dashboard')}</h1>
            </header>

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