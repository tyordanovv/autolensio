import { ChevronsUpDown, Globe, HelpCircle, LogOut, Moon, Sun } from 'lucide-react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '@/contexts/AuthContext';
import { useTheme } from '@/contexts/ThemeContext';
import { Sidebar, SidebarContent, SidebarFooter, useSidebar } from '@/components/ui/sidebar';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import { LogoMark, Wordmark } from '@/components/brand/Logo';
import { TOURS } from '@/config/tours';
import { useTransportLoads, useUserProfile } from '@/hooks/useDashboard';
import { otherLanguageName, toggleLanguage } from '@/lib/language';
import { loadStatus, todayIso } from '@/lib/transportLoads';
import { cn } from '@/lib/utils';

/* The carrier app's side navigation: words, no icons; the page you are on gets a signal-blue rule. */
const sideNavClass = ({ isActive }: { isActive: boolean }) =>
  cn(
    'relative flex h-10 items-center justify-between gap-3 rounded-[0.375rem] px-3 text-[0.9375rem] font-medium transition-colors duration-fast ease-out focus-ring',
    'before:absolute before:inset-y-2 before:left-0 before:w-[2px] before:rounded-full before:bg-sidebar-primary before:transition-opacity before:duration-fast',
    isActive
      ? 'bg-sidebar-foreground/[0.08] text-sidebar-foreground before:opacity-100'
      : 'text-sidebar-foreground/70 before:opacity-0 hover:bg-sidebar-foreground/[0.05] hover:text-sidebar-foreground',
  );

/** Open requests that carriers can still see: the number worth a glance, like the carrier app's counts. */
function OpenLoadCount() {
  const loads = useTransportLoads();
  const today = todayIso();
  const count = loads.data?.filter((load) => loadStatus(load, today) === 'open').length ?? 0;
  if (count === 0) return null;
  return <span className="figure text-[0.875rem] text-sidebar-primary">{count}</span>;
}

/** "Иван Петров" → "ИП"; an account without a name falls back to its email's first letter. */
function monogram(firstName?: string, lastName?: string, email?: string): string {
  const letters = [firstName, lastName].map((part) => part?.trim().charAt(0) ?? '').join('');
  return (letters || email?.charAt(0) || '·').toLocaleUpperCase();
}

function AccountMenu() {
  const { user, logout } = useAuth();
  const profile = useUserProfile();
  const { t, i18n } = useTranslation();
  const { theme, toggleTheme } = useTheme();
  const { isMobile, setOpenMobile } = useSidebar();
  const navigate = useNavigate();

  const email = profile.data?.email ?? user?.email ?? '';
  const name = [profile.data?.firstName, profile.data?.lastName].filter(Boolean).join(' ').trim();

  const replayTour = (route: string, id: string) => {
    // On phones the sidebar is a sheet over the page: it has to go before the tour starts
    // highlighting the elements underneath it.
    setOpenMobile(false);
    navigate(route, { state: { startTour: id }, replace: true });
  };

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <button
          type="button"
          aria-label={t('nav.accountMenu')}
          className={cn(
            'flex w-full items-center gap-2.5 rounded-[var(--radius-control)] border border-sidebar-foreground/10 bg-sidebar-foreground/[0.04] p-3 text-left',
            'transition-colors duration-fast ease-out hover:bg-sidebar-foreground/[0.07] data-[state=open]:bg-sidebar-foreground/[0.07] focus-ring',
          )}
        >
          <span
            aria-hidden="true"
            className="grid h-9 w-9 shrink-0 place-items-center rounded-[0.375rem] bg-primary font-display text-[0.875rem] font-bold text-primary-foreground"
          >
            {monogram(profile.data?.firstName, profile.data?.lastName, email)}
          </span>
          <span className="min-w-0 flex-1">
            <span className="block truncate text-[0.875rem] font-semibold leading-tight text-sidebar-foreground">
              {name || email}
            </span>
            {name && (
              <span className="mt-0.5 block truncate text-[0.75rem] leading-tight text-sidebar-foreground/60">{email}</span>
            )}
          </span>
          <ChevronsUpDown className="h-4 w-4 shrink-0 text-sidebar-foreground/50" aria-hidden />
        </button>
      </DropdownMenuTrigger>
      {/* Opening to the right would run off a phone screen: the sidebar sheet already takes most of it. */}
      <DropdownMenuContent side={isMobile ? 'top' : 'right'} align="end" collisionPadding={12} className="w-60">
        <DropdownMenuLabel className="truncate font-normal text-muted-foreground">{email}</DropdownMenuLabel>
        <DropdownMenuSeparator />
        {/* Theme and language keep the menu open: the page changes behind it, which is the confirmation. */}
        <DropdownMenuItem
          onSelect={(event) => {
            event.preventDefault();
            toggleTheme();
          }}
        >
          {theme === 'dark' ? <Sun className="mr-2 h-4 w-4" /> : <Moon className="mr-2 h-4 w-4" />}
          {theme === 'dark' ? t('nav.lightMode') : t('nav.darkMode')}
        </DropdownMenuItem>
        <DropdownMenuItem
          onSelect={(event) => {
            event.preventDefault();
            toggleLanguage(i18n);
          }}
        >
          <Globe className="mr-2 h-4 w-4" />
          {otherLanguageName(i18n)}
        </DropdownMenuItem>
        <DropdownMenuSeparator />
        <DropdownMenuLabel className="flex items-center text-xs font-medium text-muted-foreground">
          <HelpCircle className="mr-2 h-3.5 w-3.5" aria-hidden />
          {t('onboarding.replayMenu.trigger')}
        </DropdownMenuLabel>
        {TOURS.map((tour) => (
          <DropdownMenuItem key={tour.id} className="pl-8" onClick={() => replayTour(tour.route, tour.id)}>
            {t(`onboarding.replayMenu.${tour.id}`)}
          </DropdownMenuItem>
        ))}
        <DropdownMenuSeparator />
        <DropdownMenuItem onClick={logout}>
          <LogOut className="mr-2 h-4 w-4" />
          {t('nav.logout')}
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}

/**
 * The signed-in frame's ink sidebar, as in the carrier app: the brand with "за автокъщи", the
 * destinations (Превоз with the open requests), and the account card at the bottom, which holds
 * theme, language, the tour replays and sign-out. On phones it is a sheet opened from the top bar.
 */
export function AppSidebar() {
  const { t } = useTranslation();
  const { isMobile, setOpenMobile } = useSidebar();

  const items = [
    { title: t('nav.overview'), url: '/' },
    { title: t('nav.advancedAnalytics'), url: '/analytics' },
    { title: t('nav.savedConfigs'), url: '/saved-configs' },
    { title: t('nav.garage'), url: '/garage' },
    { title: t('nav.transport'), url: '/transport', count: <OpenLoadCount /> },
    { title: t('nav.marketSignals'), url: '/market-signals' },
    { title: t('nav.profile'), url: '/profile' },
  ];

  const closeOnPhone = () => {
    if (isMobile) setOpenMobile(false);
  };

  return (
    <Sidebar collapsible="offcanvas" className="border-r-0">
      <SidebarContent className="gap-0">
        <Link
          to="/"
          onClick={closeOnPhone}
          aria-label={`Autolensio ${t('nav.tagline')}`}
          className="mx-3 mt-4 flex items-center gap-2.5 rounded-[var(--radius-control)] px-2 py-2 focus-ring"
        >
          <LogoMark className="h-7 w-7 shrink-0 text-sidebar-foreground" irisClassName="fill-sidebar-primary" />
          <span className="leading-none">
            <Wordmark className="block text-[1.1875rem] text-sidebar-foreground" />
            <span className="mt-1 block font-display text-[0.8125rem] font-semibold text-sidebar-primary">
              {t('nav.tagline')}
            </span>
          </span>
        </Link>

        <nav aria-label={t('nav.navigation')} className="mt-6 px-3">
          <ul className="space-y-0.5">
            {items.map((item) => (
              <li key={item.url}>
                <NavLink to={item.url} end={item.url === '/'} onClick={closeOnPhone} className={sideNavClass}>
                  {item.title}
                  {item.count}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>
      </SidebarContent>

      <SidebarFooter className="p-3 pt-6">
        <AccountMenu />
      </SidebarFooter>
    </Sidebar>
  );
}

export default AppSidebar;
