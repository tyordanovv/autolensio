import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Loader2, AlertCircle, Lock } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { API_ROOT } from '@/lib/config';

const ResetPassword = () => {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') ?? '';

  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [tokenError, setTokenError] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setTokenError(false);

    if (newPassword !== confirmPassword) {
      setError(t('resetPassword.passwordMismatch'));
      return;
    }

    setIsSubmitting(true);

    try {
      const res = await fetch(`${API_ROOT}/auth/reset-password`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'ngrok-skip-browser-warning': 'true',
        },
        body: JSON.stringify({ token, newPassword }),
      });

      if (res.ok) {
        navigate('/login', { replace: true, state: { passwordReset: true } });
        return;
      }

      let body: { error?: string } = {};
      try {
        body = await res.json();
      } catch {
        // ignore parse error
      }

      if (res.status === 400 && body.error === 'INVALID_OR_EXPIRED_TOKEN') {
        setTokenError(true);
      } else {
        setError(t('resetPassword.resetFailed'));
      }
    } catch {
      setError(t('resetPassword.resetFailed'));
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-background p-4">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_var(--tw-gradient-stops))] from-secondary/20 via-background to-background" />

      <div className="relative w-full max-w-md animate-fade-in">
        <div className="text-center mb-8">
          <img src="/logo.jpg" alt="Autolensio" className="w-16 h-16 rounded-2xl mb-4 inline-block" />
          <h1 className="text-2xl font-bold text-foreground">{t('resetPassword.title')}</h1>
          <p className="text-muted-foreground mt-2">{t('resetPassword.subtitle')}</p>
        </div>

        <div className="card-glass p-6 sm:p-8">
          <form onSubmit={handleSubmit} className="space-y-5">
            {tokenError && (
              <div className="flex items-start gap-3 p-4 rounded-lg bg-destructive/10 border border-destructive/20 text-destructive animate-fade-in">
                <AlertCircle className="w-5 h-5 flex-shrink-0 mt-0.5" />
                <div className="text-sm">
                  {t('resetPassword.expiredToken')}{' '}
                  <Link
                    to="/forgot-password"
                    className="underline underline-offset-2 font-medium hover:opacity-80 transition-opacity"
                  >
                    {t('resetPassword.requestNewLink')}
                  </Link>
                </div>
              </div>
            )}

            {error && !tokenError && (
              <div className="flex items-start gap-3 p-4 rounded-lg bg-destructive/10 border border-destructive/20 text-destructive animate-fade-in">
                <AlertCircle className="w-5 h-5 flex-shrink-0 mt-0.5" />
                <div className="text-sm">{error}</div>
              </div>
            )}

            <div className="space-y-2">
              <Label htmlFor="newPassword" className="text-foreground">{t('resetPassword.newPassword')}</Label>
              <div className="relative">
                <Lock className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                <Input
                  id="newPassword"
                  type="password"
                  placeholder="••••••••"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  required
                  className="input-automotive pl-11 h-12"
                  disabled={isSubmitting || tokenError}
                />
              </div>
            </div>

            <div className="space-y-2">
              <Label htmlFor="confirmPassword" className="text-foreground">{t('resetPassword.confirmPassword')}</Label>
              <div className="relative">
                <Lock className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                <Input
                  id="confirmPassword"
                  type="password"
                  placeholder="••••••••"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                  className="input-automotive pl-11 h-12"
                  disabled={isSubmitting || tokenError}
                />
              </div>
            </div>

            <Button
              type="submit"
              className="w-full h-12 btn-primary-glow text-primary-foreground font-semibold"
              disabled={isSubmitting || tokenError}
            >
              {isSubmitting ? (
                <>
                  <Loader2 className="mr-2 h-5 w-5 animate-spin" />
                  {t('resetPassword.resetting')}
                </>
              ) : (
                t('resetPassword.resetButton')
              )}
            </Button>

            <div className="text-center">
              <Link
                to="/login"
                className="text-sm transition-colors hover:opacity-80"
                style={{ color: '#1a56db' }}
              >
                {t('forgotPassword.backToLogin')}
              </Link>
            </div>
          </form>
        </div>

        <p className="text-center text-sm text-muted-foreground mt-6">{t('login.secureAuth')}</p>
      </div>
    </div>
  );
};

export default ResetPassword;
