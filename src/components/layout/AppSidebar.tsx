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

  return (
    <Sidebar collapsible="icon">
      <SidebarContent>
        {/* Logo */}
        <div className="p-4 border-b border-sidebar-border">
          <div className="flex items-center gap-3">
            <img src={"/logo.jpg"} alt="Autolensio" className="w-10 h-10 rounded-xl flex-shrink-0" />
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
                  <SidebarMenuButton tooltip={item.title} onClick={handleComingSoon} className="flex items-center gap-3 opacity-60 hover:opacity-100 cursor-pointer hover:bg-sidebar-accent">
                    <item.icon className="h-4 w-4" />
                    <span>{item.title}</span>
                  </SidebarMenuButton>
                </SidebarMenuItem>
              ))}
            </SidebarMenu>
          </SidebarGroupContent>
        </SidebarGroup>
      </SidebarContent>

      <SidebarFooter>
        <div className="p-4 border-t border-sidebar-border space-y-2">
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
            className="w-full justify-start text-sidebar-foreground/70 hover:text-sidebar-foreground hover:bg-sidebar-accent"
          >
            {theme === 'dark' ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            {!collapsed && <span className="ml-2">{theme === 'dark' ? 'Light mode' : 'Dark mode'}</span>}
          </Button>

          {/* Language toggle */}
          <Button
            variant="ghost"
            size={collapsed ? 'icon' : 'sm'}
            onClick={toggleLang}
            className="w-full justify-start text-sidebar-foreground/70 hover:text-sidebar-foreground hover:bg-sidebar-accent"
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
                className="w-full justify-start text-sidebar-foreground/70 hover:text-sidebar-foreground hover:bg-sidebar-accent"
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
            className="w-full justify-start text-sidebar-foreground/70 hover:text-sidebar-foreground hover:bg-sidebar-accent"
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