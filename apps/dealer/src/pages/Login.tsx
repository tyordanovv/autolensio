import { useState } from 'react';
import { LogoMark } from '@/components/brand/Logo';
import { useNavigate, useLocation, Link } from 'react-router-dom';
import { useAuth, AuthApiError } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Checkbox } from '@/components/ui/checkbox';
import {
  Loader2, AlertCircle, Mail, Lock, User, Phone, Eye, EyeOff,
  Building2, MapPin, Globe, ArrowLeft, MailCheck, Store, Truck,
} from 'lucide-react';
import { useTranslation, Trans } from 'react-i18next';
import { normalizeStorefrontUrl } from '@/lib/storefront';
import { TERMS_VERSION, TERMS_PATH, PRIVACY_PATH } from '@/lib/legal';
import { CARRIER_APP_URL, GOOGLE_CLIENT_ID } from '@/lib/config';
import GoogleSignInButton from '@/components/auth/GoogleSignInButton';
import AuthFooter from '@/components/auth/AuthFooter';
import { toast } from 'sonner';

/** The backend caps names at 20 characters; Google's can be longer. */
const NAME_MAX = 20;

/** A Google sign-up in progress: the account is verified by Google, the profile is still missing. */
interface GoogleSignup {
  signupToken: string;
  email: string;
}

const Login = ({ initialRegister = false }: { initialRegister?: boolean }) => {
  const { t } = useTranslation();
  const [isRegister, setIsRegister] = useState(initialRegister);
  const [step, setStep] = useState<1 | 2>(1);
  const [registeredEmail, setRegisteredEmail] = useState<string | null>(null);
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [phone, setPhone] = useState('');
  const [officialDealer, setOfficialDealer] = useState(false);
  const [dealershipName, setDealershipName] = useState('');
  const [dealershipCity, setDealershipCity] = useState('');
  const [storefrontUrl, setStorefrontUrl] = useState('');
  const [registeredStorefront, setRegisteredStorefront] = useState<string | null>(null);
  const [acceptedTerms, setAcceptedTerms] = useState(false);
  const [marketingConsent, setMarketingConsent] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string> | null>(null);
  const [emailNotVerified, setEmailNotVerified] = useState(false);
  const [carrierAccount, setCarrierAccount] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [googleSignup, setGoogleSignup] = useState<GoogleSignup | null>(null);

  const { login, register, googleSignIn, googleRegister, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  // The full destination, query and hash included: email deep links (an analytics slice's
  // ?minPs=… filters, /garage?car=…) must survive the detour through the login form.
  const fromLocation = (location.state as { from?: { pathname: string; search?: string; hash?: string } })?.from;
  const from = fromLocation
    ? `${fromLocation.pathname}${fromLocation.search ?? ''}${fromLocation.hash ?? ''}`
    : '/';

  // Not while a submit is in flight: the handler navigates itself, sometimes to a next_path from
  // the backend (/garage after a Google sign-up), which this generic redirect would override.
  if (isAuthenticated && !isSubmitting) {
    navigate(from, { replace: true });
  }

  const resetMessages = () => {
    setError(null);
    setFieldErrors(null);
    setEmailNotVerified(false);
    setCarrierAccount(false);
  };

  // Human-readable label for a backend validation field key
  const fieldLabel = (field: string): string => {
    const labels: Record<string, string> = {
      email: t('login.email'),
      password: t('login.password'),
      firstName: t('login.firstName'),
      lastName: t('login.lastName'),
      phone: t('login.phone'),
      dealershipName: t('login.dealershipName'),
      dealershipCity: t('login.dealershipCity'),
      dealershipInfoComplete: t('login.dealershipStep'),
      acceptedTermsVersion: t('login.termsLabel'),
      storefrontUrl: t('login.storefrontUrl'),
      storefrontUrlValid: t('login.storefrontUrl'),
    };
    return labels[field] ?? field;
  };

  const STEP2_FIELDS = [
    'dealershipName', 'dealershipCity', 'dealershipInfoComplete', 'officialDealer', 'acceptedTermsVersion',
    'storefrontUrl', 'storefrontUrlValid',
  ];

  const switchMode = (register: boolean) => {
    setIsRegister(register);
    setStep(1);
    setRegisteredEmail(null);
    setAcceptedTerms(false);
    setMarketingConsent(true);
    setGoogleSignup(null);
    resetMessages();
  };

  // Errors the dealer can act on, in their language. The backend's own messages are English
  // diagnostics; anything not listed here still falls back to them.
  const knownErrorMessages: Record<string, string> = {
    AUTHENTICATION_ERROR: t('login.invalidCredentials'),
    EMAIL_ALREADY_EXISTS: t('login.emailAlreadyExists'),
    EMAIL_REGISTERED_WITH_GOOGLE: t('login.emailRegisteredWithGoogle'),
    GOOGLE_SIGN_IN_REQUIRED: t('login.googleSignInRequired'),
    INVALID_GOOGLE_TOKEN: t('login.googleFailed'),
    GOOGLE_EMAIL_NOT_VERIFIED: t('login.googleEmailNotVerified'),
    GOOGLE_ACCOUNT_MISMATCH: t('login.googleAccountMismatch'),
    GOOGLE_SIGN_IN_DISABLED: t('login.googleUnavailable'),
    GOOGLE_SIGNUP_EXPIRED: t('login.googleSignupExpired'),
  };
  /** Errors about the email itself — shown on step 1, where the email field is. */
  const EMAIL_ERROR_CODES = ['EMAIL_ALREADY_EXISTS', 'EMAIL_REGISTERED_WITH_GOOGLE'];

  const handleAuthError = (err: unknown, registering: boolean) => {
    if (err instanceof AuthApiError && err.code === 'CARRIER_ACCOUNT') {
      // Signed in correctly, just in the wrong app: point to the carriers' one instead.
      setCarrierAccount(true);
    } else if (err instanceof AuthApiError && err.code === 'EMAIL_NOT_VERIFIED') {
      setEmailNotVerified(true);
    } else if (err instanceof AuthApiError && err.code === 'GOOGLE_SIGNUP_EXPIRED') {
      // The signup token lived 30 minutes; the dealer has to go through Google once more.
      setGoogleSignup(null);
      setStep(1);
      setError(knownErrorMessages.GOOGLE_SIGNUP_EXPIRED);
    } else if (err instanceof AuthApiError && err.code === 'EMAIL_ALREADY_EXISTS' && googleSignup) {
      // Someone finished registering this address meanwhile (another tab, a double submit):
      // signing in with Google now links to it.
      setGoogleSignup(null);
      setStep(1);
      setError(t('login.googleAccountExists'));
    } else if (err instanceof AuthApiError && err.code && knownErrorMessages[err.code]) {
      setError(knownErrorMessages[err.code]);
      if (registering && EMAIL_ERROR_CODES.includes(err.code)) setStep(1);
    } else if (err instanceof AuthApiError) {
      setError(err.message);
      setFieldErrors(err.fieldErrors ?? null);
      if (registering) {
        // Return to the step that contains the offending fields
        const keys = Object.keys(err.fieldErrors ?? {});
        const onlyStep2 = keys.length > 0 && keys.every((k) => STEP2_FIELDS.includes(k));
        setStep(onlyStep2 ? 2 : 1);
      }
    } else if (err instanceof TypeError) {
      // fetch() rejects with TypeError when the server is unreachable
      setError(t('login.networkError'));
    } else {
      setError(err instanceof Error ? err.message : 'An unexpected error occurred');
      if (registering) setStep(1);
    }
  };

  /** Google handed us an ID token: sign in, or start the short completion form. */
  const handleGoogleCredential = async (credential: string) => {
    resetMessages();
    setIsSubmitting(true);
    try {
      const outcome = await googleSignIn(credential);
      if (outcome.status === 'AUTHENTICATED') {
        // An existing account was joined to Google just now: say so, it changes how they sign in.
        if (outcome.link === 'LINKED') {
          toast.success(t('login.googleLinked'));
        } else if (outcome.link === 'LINKED_AND_VERIFIED') {
          toast.success(t('login.googleLinkedVerified'), { description: t('login.googleLinkedVerifiedDetail'), duration: 10000 });
        }
        navigate(outcome.nextPath ?? from, { replace: true });
        return;
      }
      setGoogleSignup({ signupToken: outcome.signupToken, email: outcome.email });
      setEmail(outcome.email);
      setFirstName(outcome.firstName.slice(0, NAME_MAX));
      setLastName(outcome.lastName.slice(0, NAME_MAX));
      setPassword('');
      setConfirmPassword('');
      setIsRegister(true);
      setStep(1);
      setAcceptedTerms(false);
      setMarketingConsent(true);
    } catch (err) {
      handleAuthError(err, false);
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    resetMessages();

    // Register is a two-step flow: personal details first, dealership info second.
    if (isRegister && step === 1) {
      if (!googleSignup && password !== confirmPassword) {
        setError(t('login.passwordMismatch'));
        return;
      }
      setStep(2);
      return;
    }

    if (isRegister && !acceptedTerms) {
      setError(t('login.termsRequired'));
      return;
    }

    // Optional — but a link that is given must be a storefront, or the import that starts on
    // email verification would only fail later, out of the dealer's sight.
    const storefront = isRegister && officialDealer ? normalizeStorefrontUrl(storefrontUrl) : null;
    if (isRegister && officialDealer && storefrontUrl.trim() && !storefront) {
      setError(t('login.storefrontUrlInvalid'));
      return;
    }

    setIsSubmitting(true);
    try {
      if (isRegister && googleSignup) {
        const nextPath = await googleRegister({
          signupToken: googleSignup.signupToken,
          firstName,
          lastName,
          phone,
          officialDealer,
          dealershipName: officialDealer ? dealershipName : null,
          dealershipCity: officialDealer ? dealershipCity : null,
          acceptedTermsVersion: TERMS_VERSION,
          marketingConsent,
          storefrontUrl: storefront,
        });
        // Verified by Google, so straight in: to the garage that is importing, or its import dialog.
        navigate(nextPath ?? from, { replace: true });
      } else if (isRegister) {
        await register({
          email,
          password,
          firstName,
          lastName,
          phone,
          officialDealer,
          dealershipName: officialDealer ? dealershipName : null,
          dealershipCity: officialDealer ? dealershipCity : null,
          acceptedTermsVersion: TERMS_VERSION,
          marketingConsent,
          storefrontUrl: storefront,
        });
        setRegisteredStorefront(storefront);
        setRegisteredEmail(email);
      } else {
        await login({ email, password });
        navigate(from, { replace: true });
      }
    } catch (err) {
      handleAuthError(err, isRegister);
    } finally {
      setIsSubmitting(false);
    }
  };

  const inputWithIcon = 'input-automotive pl-11 h-12';

  return (
    <div className="min-h-screen flex items-center justify-center bg-background p-4">
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_top,_var(--tw-gradient-stops))] from-secondary/20 via-background to-background" />

      <div className="relative w-full max-w-md animate-fade-in">
        <div className="text-center mb-8">
          <LogoMark tile title="Autolensio" className="w-16 h-16 mb-4 inline-block" />
          <h1 className="text-2xl font-bold text-foreground">{t('login.title')}</h1>
          <p className="text-muted-foreground mt-2">
            {isRegister ? t('login.createAccountSubtitle') : t('login.signInSubtitle')}
          </p>
        </div>

        <div className="card-glass p-6 sm:p-8">
          {registeredEmail ? (
            /* Post-registration success panel */
            <div className="text-center py-6 animate-fade-in">
              <div className="w-16 h-16 rounded-full bg-primary/10 flex items-center justify-center mx-auto mb-5">
                <MailCheck className="w-8 h-8 text-primary" />
              </div>
              <h2 className="text-xl font-semibold text-foreground mb-3">{t('login.registeredTitle')}</h2>
              <p className={`text-sm text-muted-foreground ${registeredStorefront ? 'mb-3' : 'mb-8'}`}>
                {t('login.registeredText', { email: registeredEmail })}
              </p>
              {registeredStorefront && (
                <p className="text-sm text-muted-foreground mb-8">
                  {t('login.registeredStorefrontText', { url: registeredStorefront })}
                </p>
              )}
              <Button
                className="w-full h-12 btn-primary-glow text-primary-foreground font-semibold"
                onClick={() => switchMode(false)}
              >
                {t('login.goToSignIn')}
              </Button>
            </div>
          ) : (
            <>
              {GOOGLE_CLIENT_ID && !googleSignup && (!isRegister || step === 1) && (
                <div className="mb-6">
                  <GoogleSignInButton
                    mode={isRegister ? 'signup' : 'signin'}
                    onCredential={handleGoogleCredential}
                    disabled={isSubmitting}
                  />
                  <div className="relative mt-6">
                    <div className="absolute inset-0 flex items-center" aria-hidden="true">
                      <div className="w-full border-t border-border" />
                    </div>
                    <div className="relative flex justify-center text-xs uppercase">
                      <span className="bg-card px-3 text-muted-foreground">{t('login.orWithEmail')}</span>
                    </div>
                  </div>
                </div>
              )}

              {isRegister && (
                /* Step indicator */
                <div className="mb-6">
                  <div className="flex items-center justify-between text-xs font-medium mb-2">
                    <span className={step === 1 ? 'text-foreground' : 'text-muted-foreground'}>
                      1. {t('login.accountStep')}
                    </span>
                    <span className={step === 2 ? 'text-foreground' : 'text-muted-foreground'}>
                      2. {t('login.dealershipStep')}
                    </span>
                  </div>
                  <div className="flex gap-2">
                    <div className="h-1.5 flex-1 rounded-full bg-primary" />
                    <div
                      className={`h-1.5 flex-1 rounded-full transition-colors ${step === 2 ? 'bg-primary' : 'bg-muted'}`}
                    />
                  </div>
                </div>
              )}

              <form onSubmit={handleSubmit} className="space-y-5">
                {error && (
                  <div className="flex items-start gap-3 p-4 rounded-lg bg-destructive/10 border border-destructive/20 text-destructive animate-fade-in">
                    <AlertCircle className="w-5 h-5 flex-shrink-0 mt-0.5" />
                    <div className="text-sm">
                      <div>{error}</div>
                      {fieldErrors && (
                        <ul className="mt-2 space-y-1 list-disc list-inside">
                          {Object.entries(fieldErrors).map(([field, message]) => (
                            <li key={field}>
                              <span className="font-medium">{fieldLabel(field)}:</span> {message}
                            </li>
                          ))}
                        </ul>
                      )}
                    </div>
                  </div>
                )}

                {emailNotVerified && (
                  <div className="flex items-start gap-3 p-4 rounded-lg bg-primary/10 border border-primary/20 text-foreground animate-fade-in">
                    <Mail className="w-5 h-5 flex-shrink-0 mt-0.5 text-primary" />
                    <div className="text-sm">{t('login.emailNotVerifiedNotice')}</div>
                  </div>
                )}

                {carrierAccount && (
                  <div role="status" className="flex items-start gap-3 p-4 rounded-lg bg-primary/10 border border-primary/20 text-foreground animate-fade-in">
                    <Truck className="w-5 h-5 flex-shrink-0 mt-0.5 text-primary" aria-hidden="true" />
                    <div className="text-sm">
                      <div>{t('login.carrierAccount')}</div>
                      <a
                        href={`${CARRIER_APP_URL}/login`}
                        className="mt-1 inline-block font-medium underline underline-offset-2 hover:opacity-80 text-primary"
                      >
                        {t('login.carrierAccountLink')}
                      </a>
                    </div>
                  </div>
                )}

                {(!isRegister || step === 1) && (
                  <>
                    {googleSignup && (
                      <div className="flex items-start gap-3 p-4 rounded-lg bg-primary/10 border border-primary/20 text-foreground animate-fade-in">
                        <MailCheck className="w-5 h-5 flex-shrink-0 mt-0.5 text-primary" />
                        <div className="text-sm">
                          <div>{t('login.googleCompleteProfile', { email: googleSignup.email })}</div>
                          <div className="mt-1 text-xs text-muted-foreground">{t('login.googleDifferentEmailHint')}</div>
                          <button
                            type="button"
                            onClick={() => { switchMode(true); setEmail(''); setFirstName(''); setLastName(''); }}
                            className="mt-1 text-xs underline underline-offset-2 hover:opacity-80 text-primary"
                            disabled={isSubmitting}
                          >
                            {t('login.googleUseAnotherAccount')}
                          </button>
                        </div>
                      </div>
                    )}

                    {isRegister && (
                      <div className="grid grid-cols-2 gap-4">
                        <div className="space-y-2">
                          <Label htmlFor="firstName" className="text-foreground">{t('login.firstName')}</Label>
                          <div className="relative">
                            <User className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                            <Input id="firstName" placeholder="Иван" value={firstName} onChange={(e) => setFirstName(e.target.value)} required minLength={2} className={inputWithIcon} disabled={isSubmitting} />
                          </div>
                        </div>
                        <div className="space-y-2">
                          <Label htmlFor="lastName" className="text-foreground">{t('login.lastName')}</Label>
                          <div className="relative">
                            <User className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                            <Input id="lastName" placeholder="Петров" value={lastName} onChange={(e) => setLastName(e.target.value)} required minLength={2} className={inputWithIcon} disabled={isSubmitting} />
                          </div>
                        </div>
                      </div>
                    )}

                    <div className="space-y-2">
                      <Label htmlFor="email" className="text-foreground">{t('login.email')}</Label>
                      <div className="relative">
                        <Mail className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                        <Input
                          id="email"
                          type="email"
                          placeholder={t('login.emailPlaceholder')}
                          value={email}
                          onChange={(e) => setEmail(e.target.value)}
                          required
                          // Comes from Google and is what Google verified; the backend ignores any other.
                          readOnly={!!googleSignup}
                          className={`${inputWithIcon} ${googleSignup ? 'opacity-70 cursor-not-allowed' : ''}`}
                          disabled={isSubmitting}
                        />
                      </div>
                    </div>

                    {isRegister && (
                      <div className="space-y-2">
                        <Label htmlFor="phone" className="text-foreground">{t('login.phone')}</Label>
                        <div className="relative">
                          <Phone className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                          <Input id="phone" type="tel" placeholder="+359 88 123 4567" value={phone} onChange={(e) => setPhone(e.target.value)} required minLength={6} className={inputWithIcon} disabled={isSubmitting} />
                        </div>
                      </div>
                    )}

                    {/* A Google sign-up has no password: Google is how this account signs in. */}
                    {!googleSignup && (
                    <div className="space-y-2">
                      <div className="flex items-center justify-between">
                        <Label htmlFor="password" className="text-foreground">{t('login.password')}</Label>
                        {!isRegister && (
                          <Link
                            to="/forgot-password"
                            className="text-xs transition-colors hover:opacity-80 text-primary"
                          >
                            {t('login.forgotPassword')}
                          </Link>
                        )}
                      </div>
                      <div className="relative">
                        <Lock className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                        <Input
                          id="password"
                          type={showPassword ? 'text' : 'password'}
                          // Dots as a placeholder made an empty field look already filled in.
                          placeholder={isRegister ? t('login.passwordHint') : undefined}
                          value={password}
                          onChange={(e) => setPassword(e.target.value)}
                          required
                          minLength={isRegister ? 8 : undefined}
                          className={`${inputWithIcon} pr-11`}
                          disabled={isSubmitting}
                        />
                        <button
                          type="button"
                          aria-label={t(showPassword ? 'login.hidePassword' : 'login.showPassword')}
                          aria-pressed={showPassword}
                          onClick={() => setShowPassword(!showPassword)}
                          className="absolute right-3 top-1/2 -translate-y-1/2 rounded text-muted-foreground hover:text-foreground transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                        >
                          {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                        </button>
                      </div>
                    </div>
                    )}

                    {isRegister && !googleSignup && (
                      <div className="space-y-2">
                        <Label htmlFor="confirmPassword" className="text-foreground">{t('login.confirmPassword')}</Label>
                        <div className="relative">
                          <Lock className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                          <Input
                            id="confirmPassword"
                            type={showConfirmPassword ? 'text' : 'password'}
                            value={confirmPassword}
                            onChange={(e) => setConfirmPassword(e.target.value)}
                            required
                            minLength={8}
                            className={`${inputWithIcon} pr-11`}
                            disabled={isSubmitting}
                          />
                          <button
                            type="button"
                            aria-label={t(showConfirmPassword ? 'login.hidePassword' : 'login.showPassword')}
                            aria-pressed={showConfirmPassword}
                            onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                            className="absolute right-3 top-1/2 -translate-y-1/2 rounded text-muted-foreground hover:text-foreground transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                          >
                            {showConfirmPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                          </button>
                        </div>
                      </div>
                    )}
                  </>
                )}

                {isRegister && step === 2 && (
                  <div className="space-y-5 animate-fade-in">
                    <div className="flex items-start gap-3 p-4 rounded-lg bg-muted/50 border border-border">
                      <Checkbox
                        id="officialDealer"
                        checked={officialDealer}
                        onCheckedChange={(checked) => setOfficialDealer(checked === true)}
                        disabled={isSubmitting}
                        className="mt-0.5"
                      />
                      <div>
                        <Label htmlFor="officialDealer" className="text-foreground cursor-pointer">
                          {t('login.officialDealerQuestion')}
                        </Label>
                        <p className="text-xs text-muted-foreground mt-1">
                          {officialDealer ? t('login.officialDealerHint') : t('login.notDealerHint')}
                        </p>
                      </div>
                    </div>

                    {officialDealer && (
                      <div className="space-y-5 animate-fade-in">
                        <div className="space-y-2">
                          <Label htmlFor="dealershipName" className="text-foreground">{t('login.dealershipName')}</Label>
                          <div className="relative">
                            <Building2 className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                            <Input id="dealershipName" placeholder={t('login.dealershipNamePlaceholder')} value={dealershipName} onChange={(e) => setDealershipName(e.target.value)} required className={inputWithIcon} disabled={isSubmitting} />
                          </div>
                        </div>
                        <div className="space-y-2">
                          <Label htmlFor="dealershipCity" className="text-foreground">{t('login.dealershipCity')}</Label>
                          <div className="relative">
                            <MapPin className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                            <Input id="dealershipCity" placeholder={t('login.dealershipCityPlaceholder')} value={dealershipCity} onChange={(e) => setDealershipCity(e.target.value)} required className={inputWithIcon} disabled={isSubmitting} />
                          </div>
                        </div>
                        <div className="space-y-2">
                          <Label htmlFor="storefrontUrl" className="text-foreground">
                            {t('login.storefrontUrl')} <span className="text-muted-foreground font-normal">{t('login.optional')}</span>
                          </Label>
                          <div className="relative">
                            <Store className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                            <Input id="storefrontUrl" type="text" inputMode="url" autoCapitalize="none" spellCheck={false} placeholder="https://yourdealer.mobile.bg" value={storefrontUrl} onChange={(e) => setStorefrontUrl(e.target.value)} className={inputWithIcon} disabled={isSubmitting} />
                          </div>
                          <p className="text-xs text-muted-foreground">{t('login.storefrontUrlHelp')}</p>
                        </div>
                      </div>
                    )}

                    <div className="space-y-2">
                      <Label htmlFor="country" className="text-foreground">{t('login.country')}</Label>
                      <div className="relative">
                        <Globe className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                        <Input id="country" value={t('login.countryBulgaria')} readOnly className={`${inputWithIcon} opacity-70 cursor-not-allowed`} tabIndex={-1} />
                      </div>
                      <p className="text-xs text-muted-foreground">{t('login.countryFixedNote')}</p>
                    </div>

                    <div className="flex items-start gap-3 p-4 rounded-lg bg-muted/50 border border-border">
                      <Checkbox
                        id="marketingConsent"
                        checked={marketingConsent}
                        onCheckedChange={(checked) => setMarketingConsent(checked === true)}
                        disabled={isSubmitting}
                        className="mt-0.5"
                      />
                      <div>
                        <Label htmlFor="marketingConsent" className="text-foreground cursor-pointer">
                          {t('login.marketingConsentLabel')}
                        </Label>
                        <p className="text-xs text-muted-foreground mt-1">
                          {t('login.marketingConsentDescription')}
                        </p>
                      </div>
                    </div>

                    {/* Terms acceptance — the last thing before the account (and the contract) is created */}
                    <div className="flex items-start gap-3 pt-1">
                      <Checkbox
                        id="acceptedTerms"
                        checked={acceptedTerms}
                        onCheckedChange={(checked) => {
                          setAcceptedTerms(checked === true);
                          if (checked === true) setError(null);
                        }}
                        disabled={isSubmitting}
                        className="mt-0.5"
                        aria-describedby="acceptedTermsLabel"
                      />
                      <Label
                        id="acceptedTermsLabel"
                        htmlFor="acceptedTerms"
                        className="text-sm font-normal text-muted-foreground cursor-pointer leading-relaxed"
                      >
                        <Trans
                          i18nKey="login.acceptTerms"
                          components={{
                            terms: (
                              <Link
                                to={TERMS_PATH}
                                target="_blank"
                                rel="noreferrer"
                                className="underline underline-offset-2 hover:opacity-80 text-primary"
                              />
                            ),
                            privacy: (
                              <Link
                                to={PRIVACY_PATH}
                                target="_blank"
                                rel="noreferrer"
                                className="underline underline-offset-2 hover:opacity-80 text-primary"
                              />
                            ),
                          }}
                        />
                      </Label>
                    </div>
                  </div>
                )}

                <div className={isRegister && step === 2 ? 'flex gap-3' : ''}>
                  {isRegister && step === 2 && (
                    <Button
                      type="button"
                      variant="outline"
                      className="h-12 px-5"
                      onClick={() => { setStep(1); resetMessages(); }}
                      disabled={isSubmitting}
                    >
                      <ArrowLeft className="w-4 h-4 mr-2" />
                      {t('login.back')}
                    </Button>
                  )}
                  <Button type="submit" className="w-full h-12 btn-primary-glow text-primary-foreground font-semibold" disabled={isSubmitting}>
                    {isSubmitting ? (
                      <>
                        <Loader2 className="mr-2 h-5 w-5 animate-spin" />
                        {isRegister ? t('login.creatingAccount') : t('login.signingIn')}
                      </>
                    ) : isRegister ? (
                      step === 1 ? t('login.continue') : t('login.createAccount')
                    ) : (
                      t('login.signIn')
                    )}
                  </Button>
                </div>
              </form>

              <div className="mt-6 text-center">
                <button
                  type="button"
                  onClick={() => switchMode(!isRegister)}
                  className="text-sm text-primary hover:text-primary/80 transition-colors"
                >
                  {isRegister ? t('login.alreadyHaveAccount') : t('login.noAccount')}
                </button>
              </div>
            </>
          )}
        </div>

        <AuthFooter />
      </div>
    </div>
  );
};

export default Login;
