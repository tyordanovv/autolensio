import { LayoutDashboard, BarChart3, LogOut, Globe, Bookmark, UserCircle, Car, Zap, Sun, Moon, HelpCircle } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { useToast } from '@/hooks/use-toast';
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
import { Button } from '@/components/ui/button';
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu';
import { TOURS } from '@/config/tours';
import { cn } from '@/lib/utils';

export function AppSidebar() {
  const { state, isMobile, setOpenMobile } = useSidebar();
  const collapsed = state === 'collapsed';
  const { user, logout } = useAuth();
  const { t, i18n } = useTranslation();
  const { toast } = useToast();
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
    { title: t('nav.profile'), url: '/profile', icon: UserCircle },
  ];

  const comingSoonItems = [
    { title: t('nav.automaticAnalytics'), url: '/automatic-analytics', icon: Zap },
  ];

  const handleComingSoon = () => {
    toast({ title: t('nav.comingSoon'), duration: 2000 });
  };

  const toggleLang = () => {
    const next = i18n.language === 'bg' ? 'en' : 'bg';
    i18n.changeLanguage(next);
    localStorage.setItem('app-language', next);
  };

  // Collapsed, w-full resolves against the 1rem left inside p-4 and crushes the
  // icons, so pin them to the same 2rem box the nav buttons collapse to.
  const footerButtonClass = cn(
    'text-sidebar-foreground/70 hover:text-sidebar-foreground hover:bg-sidebar-accent',
    collapsed ? 'h-8 w-8 justify-center p-0' : 'w-full justify-start',
  );

  return (
    <Sidebar collapsible="icon">
      <SidebarContent>
        {/* Logo. Collapsed, the rail is only 3rem wide, so it has to drop to the
            same p-2 + 2rem box the nav items below already collapse to. */}
        <div className={cn('border-b border-sidebar-border', collapsed ? 'p-2' : 'p-4')}>
          <div className={cn('flex items-center', collapsed ? 'justify-center' : 'gap-3')}>
            <img
              src={"/logo.jpg"}
              alt="Autolensio"
              className={cn('rounded-xl flex-shrink-0 object-cover', collapsed ? 'h-8 w-8' : 'h-10 w-10')}
            />
            {!collapsed && (
              <span className="font-semibold text-sidebar-foreground">{t('nav.appName')}</span>
            )}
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
              {comingSoonItems.map((item) => (
                <SidebarMenuItem key={item.title}>
                  {/* Looked like any other link but did nothing visible but a 2-second toast. The
                      badge says up front that it isn't open yet. */}
                  <SidebarMenuButton
                    tooltip={`${item.title} · ${t('nav.comingSoonBadge')}`}
                    onClick={handleComingSoon}
                    aria-disabled
                    className="flex items-center gap-3 text-sidebar-foreground/60 cursor-default hover:bg-transparent hover:text-sidebar-foreground/60"
                  >
                    <item.icon className="h-4 w-4" />
                    <span>{item.title}</span>
                    <span className="ml-auto rounded-full border border-sidebar-border px-1.5 py-px text-[10px] font-medium uppercase tracking-wide">
                      {t('nav.comingSoonBadge')}
                    </span>
                  </SidebarMenuButton>
                </SidebarMenuItem>
              ))}
            </SidebarMenu>
          </SidebarGroupContent>
        </SidebarGroup>
      </SidebarContent>

      <SidebarFooter>
        <div className={cn('border-t border-sidebar-border', collapsed ? 'p-2 space-y-1' : 'p-4 space-y-2')}>
          {!collapsed && (
            <div className="text-sm text-sidebar-foreground/70 truncate pb-1">
              {user?.email}
            </div>
          )}

          {/* Theme toggle */}
          <Button
            variant="ghost"
            size={collapsed ? 'icon' : 'sm'}
            onClick={toggleTheme}
            className={footerButtonClass}
          >
            {theme === 'dark' ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            {!collapsed && <span className="ml-2">{theme === 'dark' ? t('nav.lightMode') : t('nav.darkMode')}</span>}
          </Button>

          {/* Language toggle */}
          <Button
            variant="ghost"
            size={collapsed ? 'icon' : 'sm'}
            onClick={toggleLang}
            className={footerButtonClass}
          >
            <Globe className="h-4 w-4" />
            {!collapsed && <span className="ml-2">{i18n.language === 'bg' ? 'English' : 'Български'}</span>}
          </Button>

          {/* Replay an onboarding tour on demand */}
          <DropdownMenu>
            <DropdownMenuTrigger asChild>
              <Button
                variant="ghost"
                size={collapsed ? 'icon' : 'sm'}
                className={footerButtonClass}
              >
                <HelpCircle className="h-4 w-4" />
                {!collapsed && <span className="ml-2">{t('onboarding.replayMenu.trigger')}</span>}
              </Button>
            </DropdownMenuTrigger>
            {/* Opening to the right would run off a phone screen, since the
                sidebar sheet already takes most of its width. */}
            <DropdownMenuContent
              side={isMobile ? 'top' : 'right'}
              align={isMobile ? 'start' : 'end'}
              collisionPadding={12}
            >
              {TOURS.map(tour => (
                <DropdownMenuItem key={tour.id} onClick={() => replayTour(tour.route, tour.id)}>
                  {t(`onboarding.replayMenu.${tour.id}`)}
                </DropdownMenuItem>
              ))}
            </DropdownMenuContent>
          </DropdownMenu>
          <Button
            variant="ghost"
            size={collapsed ? 'icon' : 'sm'}
            onClick={logout}
            className={footerButtonClass}
          >
            <LogOut className="h-4 w-4" />
            {!collapsed && <span className="ml-2">{t('nav.logout')}</span>}
          </Button>
        </div>
      </SidebarFooter>
    </Sidebar>
  );
}

export default AppSidebar;