import { useEffect, useRef, useState } from 'react';
import { LogoMark } from '@/components/brand/Logo';
import { Link, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { Loader2, AlertCircle, Mail, CheckCircle2 } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Switch } from '@/components/ui/switch';
import {
  EmailList,
  EmailPreferences as Preferences,
  fetchPublicEmailPreferences,
  unsubscribeFromList,
  updatePublicEmailPreferences,
} from '@/services/dashboardApi';

type Status = 'loading' | 'invalid' | 'ready' | 'saving' | 'saved' | 'unsubscribed';

const isEmailList = (value: string | null): value is EmailList => value === 'marketing' || value === 'service';

/**
 * Reached from every campaign and product-notification footer, no login required. Two ways in:
 * "Настройки на известията" shows both switches; "Отписване" (`action=unsubscribe&list=…`)
 * switches that one list off on arrival — an unsubscribe link must never need a second click —
 * and offers an undo for the people who clicked it by accident.
 */
const EmailPreferences = () => {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const listParam = searchParams.get('list');
  const unsubscribeList = searchParams.get('action') === 'unsubscribe' && isEmailList(listParam) ? listParam : null;

  const [status, setStatus] = useState<Status>(token ? 'loading' : 'invalid');
  const [marketingConsent, setMarketingConsent] = useState(false);
  const [serviceNotifications, setServiceNotifications] = useState(true);
  const [saveFailed, setSaveFailed] = useState(false);
  const started = useRef(false);

  const apply = (prefs: Preferences) => {
    setMarketingConsent(prefs.marketingConsent);
    setServiceNotifications(prefs.serviceNotifications);
  };

  useEffect(() => {
    // Guarded so React's double-invoked effects in dev can't send the unsubscribe twice.
    if (!token || started.current) return;
    started.current = true;
    const load = unsubscribeList ? unsubscribeFromList(token, unsubscribeList) : fetchPublicEmailPreferences(token);
    load
      .then((prefs) => {
        apply(prefs);
        setStatus(unsubscribeList ? 'unsubscribed' : 'ready');
      })
      .catch(() => setStatus('invalid'));
  }, [token, unsubscribeList]);

  const save = async (update: { marketingConsent?: boolean; serviceNotifications?: boolean }, next: Status) => {
    if (!token) return;
    setStatus('saving');
    setSaveFailed(false);
    try {
      apply(await updatePublicEmailPreferences(token, update));
      setStatus(next);
    } catch {
      setSaveFailed(true);
      setStatus('ready');
    }
  };

  const undo = () => save(
    unsubscribeList === 'marketing' ? { marketingConsent: true } : { serviceNotifications: true },
    'saved',
  );

  return (
    <div className="min-h-screen flex items-center justify-center bg-background p-4">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_var(--tw-gradient-stops))] from-secondary/20 via-background to-background" />

      <div className="relative w-full max-w-md animate-fade-in">
        <div className="text-center mb-8">
          <LogoMark tile title="Autolensio" className="w-16 h-16 mb-4 inline-block" />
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

          {status === 'unsubscribed' && unsubscribeList && (
            <div className="text-center space-y-4">
              <CheckCircle2 className="w-10 h-10 mx-auto text-green-500" />
              <p className="text-foreground font-medium">
                {unsubscribeList === 'marketing'
                  ? t('emailPreferencesPage.unsubscribedMarketing')
                  : t('emailPreferencesPage.unsubscribedService')}
              </p>
              <p className="text-sm text-muted-foreground">{t('emailPreferencesPage.unsubscribedDesc')}</p>
              <Button variant="outline" onClick={undo} className="w-full h-11">
                {t('emailPreferencesPage.undo')}
              </Button>
              <Button variant="ghost" onClick={() => setStatus('ready')} className="w-full">
                {t('emailPreferencesPage.manageAll')}
              </Button>
            </div>
          )}

          {(status === 'ready' || status === 'saving') && (
            <>
              <div className="flex items-center justify-between gap-4">
                <div className="space-y-0.5">
                  <p className="text-sm font-medium">{t('emailPreferencesPage.serviceNotificationsLabel')}</p>
                  <p className="text-sm text-muted-foreground">
                    {t('emailPreferencesPage.serviceNotificationsDescription')}
                  </p>
                </div>
                <Switch
                  checked={serviceNotifications}
                  onCheckedChange={setServiceNotifications}
                  disabled={status === 'saving'}
                  aria-label={t('emailPreferencesPage.serviceNotificationsLabel')}
                />
              </div>
              <div className="flex items-center justify-between gap-4">
                <div className="space-y-0.5">
                  <p className="text-sm font-medium">{t('emailPreferencesPage.marketingConsentLabel')}</p>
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
              <p className="text-xs text-muted-foreground">{t('emailPreferencesPage.transactionalNote')}</p>
              {saveFailed && <p className="text-sm text-destructive">{t('emailPreferencesPage.saveFailed')}</p>}
              <Button
                onClick={() => save({ marketingConsent, serviceNotifications }, 'saved')}
                disabled={status === 'saving'}
                className="w-full h-11"
              >
                {status === 'saving' ? t('emailPreferencesPage.saving') : t('emailPreferencesPage.save')}
              </Button>
            </>
          )}

          {status === 'saved' && (
            <div className="text-center space-y-4">
              <Mail className="w-10 h-10 mx-auto text-green-500" />
              <p className="text-foreground font-medium">{t('emailPreferencesPage.saved')}</p>
              <Button asChild variant="outline" className="w-full h-11 mt-2">
                <Link to="/">{t('emailPreferencesPage.toApp')}</Link>
              </Button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};

export default EmailPreferences;
