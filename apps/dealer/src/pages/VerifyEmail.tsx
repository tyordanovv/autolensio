import { useEffect, useState } from 'react';
import { LogoMark } from '@/components/brand/Logo';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth, AuthApiError } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Loader2, CheckCircle2, AlertCircle } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { CARRIER_APP_URL } from '@/lib/config';

type Status = 'verifying' | 'success' | 'already' | 'carrier' | 'error';

const VerifyEmail = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const { verifyEmail, isAuthenticated } = useAuth();
  const [status, setStatus] = useState<Status>(token ? 'verifying' : 'error');
  // Where onboarding continues — the garage that is loading the dealer's cars, or the import
  // dialog. The backend decides, since only it knows whether an import was started.
  const [nextPath, setNextPath] = useState('/');

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    verifyEmail(token)
      .then((path) => {
        if (cancelled) return;
        setNextPath(path ?? '/');
        setStatus('success');
      })
      .catch((err) => {
        if (cancelled) return;
        if (err instanceof AuthApiError && err.code === 'CARRIER_ACCOUNT') {
          // Verified all the same; the account just belongs in the carriers' app.
          setStatus('carrier');
          return;
        }
        // A second click on the same link (or opening it on another device) is not a failure.
        setStatus(err instanceof AuthApiError && err.code === 'EMAIL_ALREADY_VERIFIED' ? 'already' : 'error');
      });
    return () => { cancelled = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token]);

  useEffect(() => {
    if (status !== 'success') return;
    const id = setTimeout(() => navigate(nextPath, { replace: true }), 1500);
    return () => clearTimeout(id);
  }, [status, nextPath, navigate]);

  return (
    <div className="min-h-screen flex items-center justify-center bg-background p-4">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_var(--tw-gradient-stops))] from-secondary/20 via-background to-background" />

      <div className="relative w-full max-w-md animate-fade-in">
        <div className="text-center mb-8">
          <LogoMark tile title="Autolensio" className="w-16 h-16 mb-4 inline-block" />
          <h1 className="text-2xl font-bold text-foreground">{t('verifyEmail.title')}</h1>
        </div>

        <div className="card-glass p-6 sm:p-8 text-center space-y-4">
          {status === 'verifying' && (
            <>
              <Loader2 className="w-10 h-10 mx-auto animate-spin text-primary" />
              <p className="text-muted-foreground">{t('verifyEmail.verifying')}</p>
            </>
          )}

          {status === 'success' && (
            <>
              <CheckCircle2 className="w-10 h-10 mx-auto text-green-500" />
              <p className="text-foreground font-medium">{t('verifyEmail.success')}</p>
              <p className="text-sm text-muted-foreground">
                {nextPath.startsWith('/garage') ? t('verifyEmail.redirectingGarage') : t('verifyEmail.redirecting')}
              </p>
            </>
          )}

          {status === 'already' && (
            <>
              <CheckCircle2 className="w-10 h-10 mx-auto text-green-500" />
              <p className="text-foreground font-medium">{t('verifyEmail.alreadyVerified')}</p>
              <p className="text-sm text-muted-foreground">
                {isAuthenticated ? t('verifyEmail.alreadyVerifiedSignedIn') : t('verifyEmail.alreadyVerifiedDesc')}
              </p>
              <Button asChild className="w-full h-11 mt-2">
                <Link to={isAuthenticated ? '/' : '/login'}>
                  {isAuthenticated ? t('verifyEmail.continue') : t('verifyEmail.signIn')}
                </Link>
              </Button>
            </>
          )}

          {status === 'carrier' && (
            <>
              <CheckCircle2 className="w-10 h-10 mx-auto text-green-500" />
              <p className="text-foreground font-medium">{t('verifyEmail.success')}</p>
              <p className="text-sm text-muted-foreground">{t('verifyEmail.carrier')}</p>
              <Button asChild className="w-full h-11 mt-2">
                <a href={`${CARRIER_APP_URL}/login`}>{t('verifyEmail.toCarrierApp')}</a>
              </Button>
            </>
          )}

          {status === 'error' && (
            <>
              <AlertCircle className="w-10 h-10 mx-auto text-destructive" />
              <p className="text-foreground font-medium">{t('verifyEmail.failed')}</p>
              <p className="text-sm text-muted-foreground">{t('verifyEmail.failedDesc')}</p>
              <Button asChild className="w-full h-11 mt-2">
                <Link to="/login">{t('verifyEmail.backToLogin')}</Link>
              </Button>
            </>
          )}
        </div>
      </div>
    </div>
  );
};

export default VerifyEmail;
