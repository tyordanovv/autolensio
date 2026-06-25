import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Loader2, AlertCircle, Mail, CheckCircle2 } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { API_ROOT } from '@/lib/config';

const ForgotPassword = () => {
  const { t } = useTranslation();
  const [email, setEmail] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [submitted, setSubmitted] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setIsSubmitting(true);

    try {
      const res = await fetch(`${API_ROOT}/auth/forgot-password`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'ngrok-skip-browser-warning': 'true',
        },
        body: JSON.stringify({ email }),
      });

      if (!res.ok) {
        throw new Error(t('forgotPassword.requestFailed'));
      }

      setSubmitted(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : t('forgotPassword.requestFailed'));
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
          <h1 className="text-2xl font-bold text-foreground">{t('forgotPassword.title')}</h1>
          <p className="text-muted-foreground mt-2">{t('forgotPassword.subtitle')}</p>
        </div>

        <div className="card-glass p-6 sm:p-8">
          {submitted ? (
            <div className="flex flex-col items-center gap-4 py-4 text-center animate-fade-in">
              <CheckCircle2 className="w-12 h-12" style={{ color: '#1a56db' }} />
              <p className="text-foreground font-medium">{t('forgotPassword.successMessage')}</p>
              <p className="text-sm text-muted-foreground">{t('forgotPassword.successHint')}</p>
              <Link
                to="/login"
                className="mt-2 text-sm font-medium transition-colors hover:opacity-80"
                style={{ color: '#1a56db' }}
              >
                {t('forgotPassword.backToLogin')}
              </Link>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="space-y-5">
              {error && (
                <div className="flex items-start gap-3 p-4 rounded-lg bg-destructive/10 border border-destructive/20 text-destructive animate-fade-in">
                  <AlertCircle className="w-5 h-5 flex-shrink-0 mt-0.5" />
                  <div className="text-sm">{error}</div>
                </div>
              )}

              <div className="space-y-2">
                <Label htmlFor="email" className="text-foreground">{t('forgotPassword.email')}</Label>
                <div className="relative">
                  <Mail className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                  <Input
                    id="email"
                    type="email"
                    placeholder="you@example.com"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    required
                    className="input-automotive pl-11 h-12"
                    disabled={isSubmitting}
                  />
                </div>
              </div>

              <Button
                type="submit"
                className="w-full h-12 btn-primary-glow text-primary-foreground font-semibold"
                disabled={isSubmitting}
              >
                {isSubmitting ? (
                  <>
                    <Loader2 className="mr-2 h-5 w-5 animate-spin" />
                    {t('forgotPassword.sending')}
                  </>
                ) : (
                  t('forgotPassword.sendLink')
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
          )}
        </div>

        <p className="text-center text-sm text-muted-foreground mt-6">{t('login.secureAuth')}</p>
      </div>
    </div>
  );
};

export default ForgotPassword;
