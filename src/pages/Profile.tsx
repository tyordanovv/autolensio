import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import DashboardLayout from '@/components/layout/DashboardLayout';
import { useUserProfile, useUpdateEmailPreferences } from '@/hooks/useDashboard';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Switch } from '@/components/ui/switch';
import { User, CreditCard, Lock, Mail } from 'lucide-react';
import { toast } from 'sonner';
import { authFetch, getAuthHeaders, isSessionExpiredError } from '@/contexts/AuthContext';
import { API_ROOT } from '@/lib/config';
import type { UserProfile } from '@/services/dashboardApi';

const PLAN_BADGE_VARIANT: Record<string, 'default' | 'secondary' | 'outline'> = {
  PRO: 'default',
  ENTERPRISE: 'default',
  FREE: 'secondary',
};

/** The API sends -1 for "no cap"; rendering that verbatim showed the dealer a limit of "-1". */
function formatLimit(limit: number, unlimitedLabel: string): string {
  return limit < 0 ? unlimitedLabel : limit.toLocaleString();
}

function formatDate(iso: string, language: string): string {
  return new Date(iso).toLocaleDateString(language === 'bg' ? 'bg-BG' : 'en-US', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
  });
}

const ProfileSkeleton = () => (
  <div className="grid gap-6 md:grid-cols-2">
    {[0, 1].map((i) => (
      <Card key={i}>
        <CardHeader><Skeleton className="h-5 w-40" /></CardHeader>
        <CardContent className="space-y-4">
          {[0, 1, 2, 3].map((j) => (
            <div key={j} className="space-y-1">
              <Skeleton className="h-3 w-24" />
              <Skeleton className="h-5 w-48" />
            </div>
          ))}
        </CardContent>
      </Card>
    ))}
  </div>
);

/**
 * A Google-created account has no current password to type, so "change password" cannot apply.
 * Setting one goes through the reset-link email, which also proves the inbox is still theirs.
 */
const SetPasswordCard = ({ email }: { email: string }) => {
  const { t } = useTranslation();
  const [isSending, setIsSending] = useState(false);
  const [sent, setSent] = useState(false);

  const sendLink = async () => {
    setIsSending(true);
    try {
      const response = await fetch(`${API_ROOT}/auth/forgot-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
        body: JSON.stringify({ email }),
      });
      if (!response.ok) throw new Error(String(response.status));
      setSent(true);
      toast.success(t('profile.setPasswordEmailSent', { email }));
    } catch {
      toast.error(t('profile.setPasswordEmailFailed'));
    } finally {
      setIsSending(false);
    }
  };

  return (
    <Card>
      <CardHeader className="pb-3">
        <CardTitle className="flex items-center gap-2 text-base">
          <Lock className="h-4 w-4 text-muted-foreground" />
          {t('profile.changePassword')}
        </CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        <p className="text-sm text-muted-foreground">{t('profile.noPasswordGoogle')}</p>
        <Button variant="outline" size="sm" onClick={sendLink} disabled={isSending || sent}>
          {t('profile.setPassword')}
        </Button>
      </CardContent>
    </Card>
  );
};

const ChangePasswordCard = () => {
  const { t } = useTranslation();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  // Three empty password fields took half the profile page for something done once a year.
  const [open, setOpen] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (newPassword !== confirmPassword) {
      toast.error(t('profile.passwordMismatch'));
      return;
    }
    setIsSubmitting(true);
    try {
      const response = await authFetch(`${API_ROOT}/auth/change-password`, {
        method: 'POST',
        headers: getAuthHeaders(),
        body: JSON.stringify({ currentPassword, newPassword }),
      }, { allowAuthError: true }); // a 401 here means the current password is wrong
      if (!response.ok) {
        let message = t('profile.passwordChangeFailed');
        try {
          const data = await response.json();
          message = data.message || data.error || message;
        } catch {}
        toast.error(message);
        return;
      }
      toast.success(t('profile.passwordChangedSuccess'));
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setOpen(false);
    } catch (err) {
      if (!isSessionExpiredError(err)) {
        toast.error(t('profile.passwordChangeFailed'));
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Card>
      <CardHeader className={open ? undefined : 'pb-6'}>
        <CardTitle className="flex items-center gap-2 text-base">
          <Lock className="h-4 w-4 text-muted-foreground" />
          {t('profile.changePassword')}
          {!open && (
            <Button variant="outline" size="sm" className="ml-auto" onClick={() => setOpen(true)}>
              {t('profile.changePasswordOpen')}
            </Button>
          )}
        </CardTitle>
      </CardHeader>
      {open && (
      <CardContent>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="space-y-1.5">
            <Label htmlFor="currentPassword">{t('profile.currentPassword')}</Label>
            <Input
              id="currentPassword"
              type="password"
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
              required
              autoComplete="current-password"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="newPassword">{t('profile.newPassword')}</Label>
            <Input
              id="newPassword"
              type="password"
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              required
              minLength={8}
              autoComplete="new-password"
            />
          </div>
          <div className="space-y-1.5">
            <Label htmlFor="confirmPassword">{t('profile.confirmPassword')}</Label>
            <Input
              id="confirmPassword"
              type="password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              required
              minLength={8}
              autoComplete="new-password"
            />
          </div>
          <div className="flex flex-col-reverse sm:flex-row gap-2">
            <Button type="button" variant="outline" onClick={() => setOpen(false)} disabled={isSubmitting}>
              {t('savedConfigs.cancel')}
            </Button>
            <Button type="submit" disabled={isSubmitting} className="w-full sm:w-auto">
              {isSubmitting ? t('profile.updatingPassword') : t('profile.updatePassword')}
            </Button>
          </div>
        </form>
      </CardContent>
      )}
    </Card>
  );
};

const EmailPreferencesCard = ({ profile }: { profile: UserProfile }) => {
  const { t } = useTranslation();
  const [marketingConsent, setMarketingConsent] = useState(profile.marketingConsent);
  const [serviceNotifications, setServiceNotifications] = useState(profile.serviceNotifications ?? true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const updateEmailPreferences = useUpdateEmailPreferences();

  const dirty = marketingConsent !== profile.marketingConsent
    || serviceNotifications !== (profile.serviceNotifications ?? true);

  const handleSave = async () => {
    setIsSubmitting(true);
    try {
      await updateEmailPreferences.mutateAsync({ marketingConsent, serviceNotifications });
      toast.success(t('profile.emailPreferencesSaved'));
    } catch {
      toast.error(t('profile.emailPreferencesFailed'));
      setMarketingConsent(profile.marketingConsent);
      setServiceNotifications(profile.serviceNotifications ?? true);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2 text-base">
          <Mail className="h-4 w-4 text-muted-foreground" />
          {t('profile.emailPreferences')}
        </CardTitle>
      </CardHeader>
      <CardContent className="space-y-4">
        <div className="flex items-center justify-between gap-4">
          <div className="space-y-0.5">
            <p className="text-sm font-medium">{t('profile.serviceNotificationsLabel')}</p>
            <p className="text-sm text-muted-foreground">{t('profile.serviceNotificationsDescription')}</p>
          </div>
          <Switch
            checked={serviceNotifications}
            onCheckedChange={setServiceNotifications}
            aria-label={t('profile.serviceNotificationsLabel')}
          />
        </div>
        <div className="flex items-center justify-between gap-4">
          <div className="space-y-0.5">
            <p className="text-sm font-medium">{t('profile.marketingConsentLabel')}</p>
            <p className="text-sm text-muted-foreground">{t('profile.marketingConsentDescription')}</p>
          </div>
          <Switch
            checked={marketingConsent}
            onCheckedChange={setMarketingConsent}
            aria-label={t('profile.marketingConsentLabel')}
          />
        </div>
        <p className="text-xs text-muted-foreground">{t('profile.transactionalNote')}</p>
        <Button onClick={handleSave} disabled={!dirty || isSubmitting} size="sm">
          {isSubmitting ? t('profile.savingPreferences') : t('profile.savePreferences')}
        </Button>
      </CardContent>
    </Card>
  );
};

const Profile = () => {
  const { t, i18n } = useTranslation();
  const { data: profile, isLoading, error } = useUserProfile();

  if (error) {
    return (
      <DashboardLayout>
        <div className="flex items-center justify-center h-[50vh]">
          <div className="text-center">
            <p className="text-destructive text-lg">{t('profile.failedToLoad')}</p>
            <p className="text-muted-foreground mt-2">{(error as Error).message}</p>
          </div>
        </div>
      </DashboardLayout>
    );
  }

  return (
    <DashboardLayout>
      <div className="space-y-6 max-w-4xl mx-auto">
        <div className="flex flex-col gap-1 animate-fade-in">
          <h1 className="text-2xl font-bold tracking-tight">{t('profile.title')}</h1>
          <p className="text-muted-foreground">{t('profile.subtitle')}</p>
        </div>

        {isLoading ? (
          <ProfileSkeleton />
        ) : profile ? (
          <>
            <div className="grid gap-6 md:grid-cols-2">
              <Card>
                <CardHeader>
                  <CardTitle className="flex items-center gap-2 text-base">
                    <User className="h-4 w-4 text-muted-foreground" />
                    {t('profile.personalInfo')}
                  </CardTitle>
                </CardHeader>
                <CardContent className="space-y-4">
                  <Field label={t('profile.firstName')} value={profile.firstName} />
                  <Field label={t('profile.lastName')} value={profile.lastName} />
                  <Field label={t('profile.email')} value={profile.email} />
                  <Field
                    label={t('profile.memberSince')}
                    value={formatDate(profile.createdAt, i18n.language)}
                  />
                </CardContent>
              </Card>

              <Card>
                <CardHeader>
                  <CardTitle className="flex items-center gap-2 text-base">
                    <CreditCard className="h-4 w-4 text-muted-foreground" />
                    {t('profile.subscription')}
                  </CardTitle>
                </CardHeader>
                <CardContent className="space-y-4">
                  <div className="space-y-1">
                    <p className="text-xs text-muted-foreground uppercase tracking-wide">
                      {t('profile.planType')}
                    </p>
                    <Badge variant={PLAN_BADGE_VARIANT[profile.planType] ?? 'outline'}>
                      {profile.planType}
                    </Badge>
                  </div>
                  <Field
                    label={t('profile.modelLimit')}
                    value={formatLimit(profile.modelLimitPerMonth, t('profile.unlimited'))}
                    hint={t('profile.modelLimitHint')}
                  />
                  <Field
                    label={t('profile.queryLimit')}
                    value={formatLimit(profile.queryLimitPerMonth, t('profile.unlimited'))}
                    hint={t('profile.queryLimitHint')}
                  />
                  {/* "FREE" next to "unlimited" read like a contradiction; during the beta that is the deal. */}
                  {profile.modelLimitPerMonth < 0 && profile.queryLimitPerMonth < 0 && (
                    <p className="text-xs text-muted-foreground rounded-md bg-muted/50 p-2.5">
                      {t('profile.planBetaNote')}
                    </p>
                  )}
                  <a href="mailto:support@autolensio.com" className="inline-block text-xs text-primary hover:underline">
                    {t('profile.plansContact')}
                  </a>
                </CardContent>
              </Card>
            </div>

            <EmailPreferencesCard profile={profile} />
            {profile.hasPassword === false ? <SetPasswordCard email={profile.email} /> : <ChangePasswordCard />}
          </>
        ) : null}
      </div>
    </DashboardLayout>
  );
};

function Field({ label, value, hint }: { label: string; value: string; hint?: string }) {
  return (
    <div className="space-y-1">
      <p className="text-xs text-muted-foreground uppercase tracking-wide">{label}</p>
      <p className="text-sm font-medium">{value}</p>
      {hint && <p className="text-xs text-muted-foreground">{hint}</p>}
    </div>
  );
}

export default Profile;
