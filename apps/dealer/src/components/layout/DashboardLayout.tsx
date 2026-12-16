import { Menu } from 'lucide-react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { SidebarProvider, useSidebar } from '@/components/ui/sidebar';
import { LogoMark, Wordmark } from '@/components/brand/Logo';
import { AppSidebar } from './AppSidebar';
import { DashboardFooter } from './DashboardFooter';
import { OnboardingProvider } from '@/contexts/OnboardingContext';

interface DashboardLayoutProps {
  children: React.ReactNode;
}

/**
 * Phones and small tablets: the ink bar on top, as in the carrier app, with the brand and the
 * menu that opens the sidebar as a sheet. From md up the sidebar stays in place and there is no
 * bar: each page's own title says where you are.
 */
const PhoneTopBar = () => {
  const { t } = useTranslation();
  const { toggleSidebar } = useSidebar();

  return (
    <header className="sticky top-0 z-20 bg-band text-band-foreground md:hidden">
      <div className="flex h-14 items-center justify-between gap-3 px-5 sm:px-8">
        <Link to="/" aria-label={`Autolensio ${t('nav.tagline')}`} className="-ml-1 flex items-center gap-2.5 rounded-[var(--radius-control)] px-1 py-2 focus-ring">
          <LogoMark className="h-7 w-7 shrink-0" irisClassName="fill-band-signal" />
          <Wordmark className="text-[1.3125rem]" />
        </Link>
        <button
          type="button"
          onClick={toggleSidebar}
          className="-mr-2 inline-flex h-10 items-center gap-2 rounded-[var(--radius-control)] px-3 font-display text-[1.0625rem] font-semibold text-band-foreground transition-colors duration-fast hover:bg-band-foreground/[0.08] focus-ring"
        >
          <Menu className="h-5 w-5" aria-hidden />
          {t('nav.toggleMenu')}
        </button>
      </div>
    </header>
  );
};

// The desktop sidebar is part of the frame, not a panel to fold away: it is always open. Phones
// open it as a sheet (openMobile), which this does not touch.
const alwaysOpen = () => {};

const DashboardLayout = ({ children }: DashboardLayoutProps) => {
  return (
    <OnboardingProvider>
      <SidebarProvider open onOpenChange={alwaysOpen}>
        <div className="flex min-h-screen w-full bg-background">
          <AppSidebar />
          <div className="flex min-w-0 flex-1 flex-col">
            <PhoneTopBar />
            <main className="flex-1 px-5 pb-12 pt-7 sm:px-8 sm:pt-9 lg:px-10 lg:pt-10">{children}</main>
            <DashboardFooter />
          </div>
        </div>
      </SidebarProvider>
    </OnboardingProvider>
  );
};

export default DashboardLayout;
