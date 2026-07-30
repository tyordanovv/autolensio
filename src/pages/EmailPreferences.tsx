import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Loader2, AlertCircle, Mail } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Switch } from '@/components/ui/switch';
import { fetchPublicEmailPreferences, updatePublicEmailPreferences } from '@/services/dashboardApi';

type Status = 'loading' | 'invalid' | 'ready' | 'saving' | 'saved';

const EmailPreferences = () => {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const [status, setStatus] = useState<Status>(token ? 'loading' : 'invalid');
  const [marketingConsent, setMarketingConsent] = useState(false);

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    fetchPublicEmailPreferences(token)
      .then((prefs) => {
        if (cancelled) return;
        setMarketingConsent(prefs.marketingConsent);
        setStatus('ready');
      })
      .catch(() => { if (!cancelled) setStatus('invalid'); });
    return () => { cancelled = true; };
  }, [token]);

  const handleSave = async () => {
    if (!token) return;
    setStatus('saving');
    try {
      await updatePublicEmailPreferences(token, marketingConsent);
      setStatus('saved');
    } catch {
      setStatus('ready');
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-background p-4">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_var(--tw-gradient-stops))] from-secondary/20 via-background to-background" />

      <div className="relative w-full max-w-md animate-fade-in">
        <div className="text-center mb-8">
          <img src="/logo.jpg" alt="Autolensio" className="w-16 h-16 rounded-2xl mb-4 inline-block" />
          <h1 className="text-2xl font-bold text-foreground">{t('emailPreferencesPage.title')}</h1>
        </div>

        <div className="card-glass p-6 sm:p-8 space-y-4">
          {status === 'loading' && (
            <div className="text-center space-y-4">
              <Loader2 className="w-10 h-10 mx-auto animate-spin text-primary" />
              <p className="text-muted-foreground">{t('emailPreferencesPage.loading')}</p>
            </div>
          )}

          {status === 'invalid' && (
            <div className="text-center space-y-4">
              <AlertCircle className="w-10 h-10 mx-auto text-destructive" />
              <p className="text-foreground font-medium">{t('emailPreferencesPage.invalid')}</p>
              <p className="text-sm text-muted-foreground">{t('emailPreferencesPage.invalidDesc')}</p>
              <Button asChild className="w-full h-11 mt-2">
                <Link to="/login">{t('emailPreferencesPage.backToLogin')}</Link>
              </Button>
            </div>
          )}

          {(status === 'ready' || status === 'saving') && (
            <>
              <div className="flex items-center justify-between gap-4">
                <div className="space-y-0.5">
                  <p className="text-sm font-medium flex items-center gap-2">
                    <Mail className="h-4 w-4 text-muted-foreground" />
                    {t('emailPreferencesPage.marketingConsentLabel')}
                  </p>
                  <p className="text-sm text-muted-foreground">
                    {t('emailPreferencesPage.marketingConsentDescription')}
                  </p>
                </div>
                <Switch
                  checked={marketingConsent}
                  onCheckedChange={setMarketingConsent}
                  disabled={status === 'saving'}
                  aria-label={t('emailPreferencesPage.marketingConsentLabel')}
                />
              </div>
              <Button onClick={handleSave} disabled={status === 'saving'} className="w-full h-11">
                {status === 'saving' ? t('emailPreferencesPage.saving') : t('emailPreferencesPage.save')}
              </Button>
            </>
          )}

          {status === 'saved' && (
            <div className="text-center space-y-4">
              <Mail className="w-10 h-10 mx-auto text-green-500" />
              <p className="text-foreground font-medium">{t('emailPreferencesPage.saved')}</p>
              <Button asChild variant="outline" className="w-full h-11 mt-2">
                <Link to="/login">{t('emailPreferencesPage.backToLogin')}</Link>
              </Button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default EmailPreferences;
