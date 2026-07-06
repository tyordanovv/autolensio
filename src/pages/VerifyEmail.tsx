import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Loader2, CheckCircle2, AlertCircle } from 'lucide-react';
import { useTranslation } from 'react-i18next';

const VerifyEmail = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const { verifyEmail } = useAuth();
  const [status, setStatus] = useState<'verifying' | 'success' | 'error'>(token ? 'verifying' : 'error');

  useEffect(() => {
    if (!token) return;
    let cancelled = false;
    verifyEmail(token)
      .then(() => { if (!cancelled) setStatus('success'); })
      .catch(() => { if (!cancelled) setStatus('error'); });
    return () => { cancelled = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token]);

  useEffect(() => {
    if (status !== 'success') return;
    const id = setTimeout(() => navigate('/', { replace: true }), 1500);
    return () => clearTimeout(id);
  }, [status, navigate]);

  return (
    <div className="min-h-screen flex items-center justify-center bg-background p-4">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_var(--tw-gradient-stops))] from-secondary/20 via-background to-background" />

      <div className="relative w-full max-w-md animate-fade-in">
        <div className="text-center mb-8">
          <img src="/logo.jpg" alt="Autolensio" className="w-16 h-16 rounded-2xl mb-4 inline-block" />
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
              <p className="text-sm text-muted-foreground">{t('verifyEmail.redirecting')}</p>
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
