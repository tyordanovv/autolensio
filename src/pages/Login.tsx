import { useState } from 'react';
import { useNavigate, useLocation, Link } from 'react-router-dom';
import { useAuth, AuthApiError } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Checkbox } from '@/components/ui/checkbox';
import {
  Loader2, AlertCircle, Mail, Lock, User, Phone, Eye, EyeOff,
  Building2, MapPin, Globe, ArrowLeft, MailCheck, Store,
} from 'lucide-react';
import { useTranslation, Trans } from 'react-i18next';
import { normalizeStorefrontUrl } from '@/lib/storefront';
import { TERMS_VERSION, TERMS_PATH, PRIVACY_PATH } from '@/lib/legal';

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
  const [isSubmitting, setIsSubmitting] = useState(false);

  const { login, register, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  // The full destination, query and hash included: email deep links (an analytics slice's
  // ?minPs=… filters, /garage?car=…) must survive the detour through the login form.
  const fromLocation = (location.state as { from?: { pathname: string; search?: string; hash?: string } })?.from;
  const from = fromLocation
    ? `${fromLocation.pathname}${fromLocation.search ?? ''}${fromLocation.hash ?? ''}`
    : '/';

  if (isAuthenticated) {
    navigate(from, { replace: true });
  }

  const resetMessages = () => {
    setError(null);
    setFieldErrors(null);
    setEmailNotVerified(false);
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
    resetMessages();
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    resetMessages();

    // Register is a two-step flow: personal details first, dealership info second.
    if (isRegister && step === 1) {
      if (password !== confirmPassword) {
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
      if (isRegister) {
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
      if (err instanceof AuthApiError && err.code === 'EMAIL_NOT_VERIFIED') {
        setEmailNotVerified(true);
      } else if (err instanceof AuthApiError) {
        setError(err.message);
        setFieldErrors(err.fieldErrors ?? null);
        if (isRegister) {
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
        if (isRegister) setStep(1);
      }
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
          <img src={"/logo.jpg"} alt="Autolensio" className="w-16 h-16 rounded-2xl mb-4 inline-block" />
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
                <MailCheck className="w-8 h-8" style={{ color: '#1a56db' }} />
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
                    <div className="h-1.5 flex-1 rounded-full" style={{ backgroundColor: '#1a56db' }} />
                    <div
                      className="h-1.5 flex-1 rounded-full transition-colors"
                      style={{ backgroundColor: step === 2 ? '#1a56db' : 'hsl(var(--muted))' }}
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
                    <Mail className="w-5 h-5 flex-shrink-0 mt-0.5" style={{ color: '#1a56db' }} />
                    <div className="text-sm">{t('login.emailNotVerifiedNotice')}</div>
                  </div>
                )}

                {(!isRegister || step === 1) && (
                  <>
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
                        <Input id="email" type="email" placeholder="you@example.com" value={email} onChange={(e) => setEmail(e.target.value)} required className={inputWithIcon} disabled={isSubmitting} />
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
                        <Input
                          id="password"
                          type={showPassword ? 'text' : 'password'}
                          placeholder="••••••••"
                          value={password}
                          onChange={(e) => setPassword(e.target.value)}
                          required
                          minLength={isRegister ? 8 : undefined}
                          className={`${inputWithIcon} pr-11`}
                          disabled={isSubmitting}
                        />
                        <button
                          type="button"
                          tabIndex={-1}
                          onClick={() => setShowPassword(!showPassword)}
                          className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground transition-colors"
                        >
                          {showPassword ? <EyeOff className="w-5 h-5" /> : <Eye className="w-5 h-5" />}
                        </button>
                      </div>
                    </div>

                    {isRegister && (
                      <div className="space-y-2">
                        <Label htmlFor="confirmPassword" className="text-foreground">{t('login.confirmPassword')}</Label>
                        <div className="relative">
                          <Lock className="absolute left-3 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
                          <Input
                            id="confirmPassword"
                            type={showConfirmPassword ? 'text' : 'password'}
                            placeholder="••••••••"
                            value={confirmPassword}
                            onChange={(e) => setConfirmPassword(e.target.value)}
                            required
                            minLength={8}
                            className={`${inputWithIcon} pr-11`}
                            disabled={isSubmitting}
                          />
                          <button
                            type="button"
                            tabIndex={-1}
                            onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                            className="absolute right-3 top-1/2 -translate-y-1/2 text-muted-foreground hover:text-foreground transition-colors"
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
                                className="underline underline-offset-2 hover:opacity-80"
                                style={{ color: '#1a56db' }}
                              />
                            ),
                            privacy: (
                              <Link
                                to={PRIVACY_PATH}
                                target="_blank"
                                rel="noreferrer"
                                className="underline underline-offset-2 hover:opacity-80"
                                style={{ color: '#1a56db' }}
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

        <p className="text-center text-sm text-muted-foreground mt-6">{t('login.secureAuth')}</p>
      </div>
    </div>
  );
};

export default Login;
