import { LayoutDashboard, BarChart3, LogOut, Globe, Bookmark, UserCircle, ClipboardList, Zap } from 'lucide-react';
import { useToast } from '@/hooks/use-toast';
import { NavLink } from '@/components/NavLink';
import { useAuth } from '@/contexts/AuthContext';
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

export function AppSidebar() {
  const { state } = useSidebar();
  const collapsed = state === 'collapsed';
  const { user, logout } = useAuth();
  const { t, i18n } = useTranslation();
  const { toast } = useToast();

  const menuItems = [
    { title: t('nav.overview'), url: '/', icon: LayoutDashboard },
    { title: t('nav.advancedAnalytics'), url: '/analytics', icon: BarChart3 },
    { title: t('nav.savedConfigs'), url: '/saved-configs', icon: Bookmark },
    { title: t('nav.profile'), url: '/profile', icon: UserCircle },
  ];

  const comingSoonItems = [
    { title: t('nav.automaticAnalytics'), url: '/automatic-analytics', icon: Zap },
    { title: t('nav.myListings'), icon: ClipboardList },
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

          {!collapsed && (
            <div className="text-sm text-sidebar-foreground/70 truncate">
              {user?.email}
            </div>
          )}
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