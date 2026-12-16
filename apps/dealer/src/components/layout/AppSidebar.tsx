import { LayoutDashboard, BarChart3, LogOut, Globe, Bookmark, UserCircle, Car, Radar, Sun, Moon, HelpCircle, ChevronsUpDown, Truck } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { NavLink } from '@/components/NavLink';
import { useAuth } from '@/contexts/AuthContext';
import { useTheme } from '@/contexts/ThemeContext';
import { useTranslation } from 'react-i18next';
import {
  Sidebar,
  SidebarContent,
  SidebarGroup,
  SidebarGroupContent,
  SidebarGroupLabel,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  SidebarFooter,
  useSidebar,
} from '@/components/ui/sidebar';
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
import { otherLanguageName, toggleLanguage } from '@/lib/language';
import { cn } from '@/lib/utils';

export function AppSidebar() {
  const { state, isMobile, setOpenMobile } = useSidebar();
  const collapsed = state === 'collapsed';
  const { user, logout } = useAuth();
  const { t, i18n } = useTranslation();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();

  const replayTour = (route: string, id: string) => {
    // On mobile the sidebar is a sheet covering the page, so it has to go before
    // the tour starts highlighting the elements underneath it.
    setOpenMobile(false);
    navigate(route, { state: { startTour: id }, replace: true });
  };

  const menuItems = [
    { title: t('nav.overview'), url: '/', icon: LayoutDashboard },
    { title: t('nav.advancedAnalytics'), url: '/analytics', icon: BarChart3 },
    { title: t('nav.savedConfigs'), url: '/saved-configs', icon: Bookmark },
    { title: t('nav.garage'), url: '/garage', icon: Car },
    { title: t('nav.transport'), url: '/transport', icon: Truck },
    { title: t('nav.marketSignals'), url: '/market-signals', icon: Radar },
    { title: t('nav.profile'), url: '/profile', icon: UserCircle },
  ];

  return (
    <Sidebar collapsible="icon">
      <SidebarContent>
        {/* Logo. Collapsed, the rail is only 3rem wide, so it has to drop to the
            same p-2 + 2rem box the nav items below already collapse to. */}
        <div className={cn('border-b border-sidebar-border', collapsed ? 'p-2' : 'p-4')}>
          <div className={cn('flex items-center text-sidebar-foreground', collapsed ? 'justify-center' : 'gap-2')}>
            {/* Collapsed, the mark stands alone and has to name the product itself. */}
            <LogoMark title={collapsed ? 'Autolensio' : undefined} className="h-8 w-8 flex-shrink-0" />
            {!collapsed && <Wordmark className="text-[1.375rem]" />}
          </div>
        </div>

        <SidebarGroup>
          <SidebarGroupLabel>{t('nav.navigation')}</SidebarGroupLabel>
          <SidebarGroupContent>
            <SidebarMenu>
              {menuItems.map((item) => (
                <SidebarMenuItem key={item.url}>
                  <SidebarMenuButton asChild tooltip={item.title}>
                    <NavLink
                      to={item.url}
                      end={item.url === '/'}
                      className="flex items-center gap-3 hover:bg-sidebar-accent"
                      activeClassName="bg-sidebar-accent text-primary font-medium"
                    >
                      <item.icon className="h-4 w-4" />
                      <span>{item.title}</span>
                    </NavLink>
                  </SidebarMenuButton>
                </SidebarMenuItem>
              ))}
            </SidebarMenu>
          </SidebarGroupContent>
        </SidebarGroup>
      </SidebarContent>

      {/* One account button instead of five rows: the email, theme, language, the tour replays
          and sign-out are things a dealer reaches for rarely, so they wait in a menu and leave
          the rail to navigation. */}
      <SidebarFooter>
        <div className={cn('border-t border-sidebar-border', collapsed ? 'p-2' : 'p-3')}>
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <button
                type="button"
                aria-label={t('nav.accountMenu')}
                title={collapsed ? t('nav.accountMenu') : undefined}
                className={cn(
                  'flex items-center rounded-lg text-left text-sidebar-foreground transition-colors hover:bg-sidebar-accent',
                  'focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sidebar-ring data-[state=open]:bg-sidebar-accent',
                  collapsed ? 'h-8 w-8 justify-center' : 'w-full gap-3 px-2 py-2',
                )}
              >
                <span
                  className={cn(
                    'flex shrink-0 items-center justify-center rounded-full bg-primary/15 font-semibold uppercase text-primary',
                    collapsed ? 'h-7 w-7 text-xs' : 'h-8 w-8 text-sm',
                  )}
                  aria-hidden
                >
                  {user?.email?.charAt(0) ?? '?'}
                </span>
                {!collapsed && (
                  <>
                    <span className="min-w-0 flex-1 truncate text-sm">{user?.email}</span>
                    <ChevronsUpDown className="h-4 w-4 shrink-0 text-sidebar-foreground/60" aria-hidden />
                  </>
                )}
              </button>
            </DropdownMenuTrigger>
            {/* Opening to the right would run off a phone screen, since the
                sidebar sheet already takes most of its width. */}
            <DropdownMenuContent
              side={isMobile ? 'top' : 'right'}
              align="end"
              collisionPadding={12}
              className="w-60"
            >
              <DropdownMenuLabel className="truncate font-normal text-muted-foreground">{user?.email}</DropdownMenuLabel>
              <DropdownMenuSeparator />
              {/* Theme and language keep the menu open: the page changes behind it, which is the confirmation. */}
              <DropdownMenuItem onSelect={e => { e.preventDefault(); toggleTheme(); }}>
                {theme === 'dark' ? <Sun className="mr-2 h-4 w-4" /> : <Moon className="mr-2 h-4 w-4" />}
                {theme === 'dark' ? t('nav.lightMode') : t('nav.darkMode')}
              </DropdownMenuItem>
              <DropdownMenuItem onSelect={e => { e.preventDefault(); toggleLanguage(i18n); }}>
                <Globe className="mr-2 h-4 w-4" />
                {otherLanguageName(i18n)}
              </DropdownMenuItem>
              <DropdownMenuSeparator />
              {/* Replay an onboarding tour on demand */}
              <DropdownMenuLabel className="flex items-center text-xs font-medium text-muted-foreground">
                <HelpCircle className="mr-2 h-3.5 w-3.5" aria-hidden />
                {t('onboarding.replayMenu.trigger')}
              </DropdownMenuLabel>
              {TOURS.map(tour => (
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
        </div>
      </SidebarFooter>
    </Sidebar>
  );
}

export default AppSidebar;
