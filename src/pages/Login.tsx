import { useState } from 'react';
import { useNavigate, useLocation, Link } from 'react-router-dom';
import { useAuth, AuthApiError } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Loader2, AlertCircle, Mail, Lock, User } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { toast } from 'sonner';

const Login = () => {
  const { t } = useTranslation();
  const [isRegister, setIsRegister] = useState(false);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [emailNotVerified, setEmailNotVerified] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const { login, register, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const from = (location.state as { from?: { pathname: string } })?.from?.pathname || '/';

  if (isAuthenticated) {
    navigate(from, { replace: true });
  }

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setEmailNotVerified(false);
    setIsSubmitting(true);

    try {
      if (isRegister) {
        await register({ email, password, firstName, lastName });
        toast.info(t('login.verifyEmailNotice'), { duration: 8000 });
      } else {
        await login({ email, password });
      }
      navigate(from, { replace: true });
    } catch (err) {
      if (err instanceof AuthApiError && err.code === 'EMAIL_NOT_VERIFIED') {
        setEmailNotVerified(true);
      } else {
        setError(err instanceof Error ? err.message : 'An unexpected error occurred');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-background p-4">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_var(--tw-gradient-stops))] from-secondary/20 via-background to-background" />

      <div className="relative w-full max-w-md animate-fade-in">
        <div className="text-center mb-8">
          <img src={"/logo.jpg"} alt="Autolensio" className="w-16 h-16 rounded-2xl mb-4 inline-block" />
          <h1 className="text-2xl font-bold text-foreground">{t('login.title')}</h1>
          <p className="text-muted-foreground mt-2">
            {isRegister ? t('login.createAccountSubtitle') : t('login.signInSubtitle')}
          </p>
        </div>

        <div className="card-glass p-6 sm:p-8">
          <form onSubmit={handleSubmit} className="space-y-5">
            {error && (
              <div className="flex items-start gap-3 p-4 rounded-lg bg-destructive/10 border border-destructive/20 text-destructive animate-fade-in">
                <AlertCircle className="w-5 h-5 flex-shrink-0 mt-0.5" />
                <div className="text-sm">{error}</div>
              </div>
            )}

            {emailNotVerified && (
              <div className="flex items-start gap-3 p-4 rounded-lg bg-primary/10 border border-primary/20 text-foreground animate-fade-in">
                <Mail className="w-5 h-5 flex-shrink-0 mt-0.5" style={{ color: '#1a56db' }} />
                <div className="text-sm">{t('login.emailNotVerifiedNotice')}</div>
              </div>
            )}

            {isRegister && (
              <div className="grid grid-cols-2 gap-4">
                <div className="space-y-2">
                  <Label htmlFor="firstName" className="text-foreground">{t('login.firstName')}</Label>
                  <div className="relative">
                    <User className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                    <Input id="firstName" placeholder="Иван" value={firstName} onChange={(e) => setFirstName(e.target.value)} required className="input-automotive pl-11 h-12" disabled={isSubmitting} />
                  </div>
                </div>
                <div className="space-y-2">
                  <Label htmlFor="lastName" className="text-foreground">{t('login.lastName')}</Label>
                  <div className="relative">
                    <User className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                    <Input id="lastName" placeholder="Петров" value={lastName} onChange={(e) => setLastName(e.target.value)} required className="input-automotive pl-11 h-12" disabled={isSubmitting} />
                  </div>
                </div>
              </div>
            )}

            <div className="space-y-2">
              <Label htmlFor="email" className="text-foreground">{t('login.email')}</Label>
              <div className="relative">
                <Mail className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                <Input id="email" type="email" placeholder="you@example.com" value={email} onChange={(e) => setEmail(e.target.value)} required className="input-automotive pl-11 h-12" disabled={isSubmitting} />
              </div>
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <Label htmlFor="password" className="text-foreground">{t('login.password')}</Label>
                {!isRegister && (
                  <Link
                    to="/forgot-password"
                    className="text-xs transition-colors hover:opacity-80"
                    style={{ color: '#1a56db' }}
                  >
                    {t('login.forgotPassword')}
                  </Link>
                )}
              </div>
              <div className="relative">
                <Lock className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                <Input id="password" type="password" placeholder="••••••••" value={password} onChange={(e) => setPassword(e.target.value)} required className="input-automotive pl-11 h-12" disabled={isSubmitting} />
              </div>
            </div>

            <Button type="submit" className="w-full h-12 btn-primary-glow text-primary-foreground font-semibold" disabled={isSubmitting}>
              {isSubmitting ? (
                <>
                  <Loader2 className="mr-2 h-5 w-5 animate-spin" />
                  {isRegister ? t('login.creatingAccount') : t('login.signingIn')}
                </>
              ) : (
                isRegister ? t('login.createAccount') : t('login.signIn')
              )}
            </Button>
          </form>

          <div className="mt-6 text-center">
            <button
              type="button"
              onClick={() => { setIsRegister(!isRegister); setError(null); setEmailNotVerified(false); }}
              className="text-sm text-primary hover:text-primary/80 transition-colors"
            >
              {isRegister ? t('login.alreadyHaveAccount') : t('login.noAccount')}
            </button>
          </div>
        </div>

        <p className="text-center text-sm text-muted-foreground mt-6">{t('login.secureAuth')}</p>
      </div>
    </div>
  );
};

export default Login;