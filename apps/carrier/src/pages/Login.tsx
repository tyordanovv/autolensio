import { useRef, useState, type FormEvent, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { Button, Field, FormAlert, PasswordInput, TextInput } from "@/components/ui";
import { ApiError, errorMessage } from "@/lib/api";
import { DealerAccountError, useAuth } from "@/lib/auth";
import { DEALER_APP_URL } from "@/lib/config";
import { useI18n } from "@/lib/i18n";
import { usePageTitle } from "@/lib/usePageTitle";
import { isEmail } from "@/lib/validation";
import type { Messages } from "@/lib/messages";

function loginProblem(error: unknown, t: Messages): ReactNode {
  if (error instanceof DealerAccountError) {
    return (
      <>
        {t.login.dealerAccount}{" "}
        <a href={`${DEALER_APP_URL}/login`} className="font-semibold text-primary underline underline-offset-4">
          {t.login.dealerAccountLink} →
        </a>
      </>
    );
  }
  if (error instanceof ApiError) {
    if (error.code === "EMAIL_NOT_VERIFIED") return t.login.notVerified;
    if (error.code === "GOOGLE_SIGN_IN_REQUIRED") return t.login.googleOnly;
    if (error.code === "AUTHENTICATION_ERROR" || error.status === 401) return t.login.invalid;
  }
  return errorMessage(error, t);
}

export default function Login() {
  const { t } = useI18n();
  const { login } = useAuth();
  usePageTitle(t.login.title);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [errors, setErrors] = useState<{ email?: string; password?: string }>({});
  const [problem, setProblem] = useState<ReactNode>(null);
  const [pending, setPending] = useState(false);
  const emailRef = useRef<HTMLInputElement>(null);
  const passwordRef = useRef<HTMLInputElement>(null);

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const next: typeof errors = {};
    if (!email.trim()) next.email = t.validation.required;
    else if (!isEmail(email)) next.email = t.validation.email;
    if (!password) next.password = t.validation.required;
    setErrors(next);
    setProblem(null);
    if (next.email) return emailRef.current?.focus();
    if (next.password) return passwordRef.current?.focus();

    setPending(true);
    try {
      // On success the token is set and GuestOnly moves on to the trips (or wherever they were headed).
      await login(email, password);
    } catch (error) {
      setProblem(loginProblem(error, t));
      setPending(false);
    }
  };

  return (
    <>
      <h1 className="text-[clamp(2rem,6vw,2.5rem)]">{t.login.title}</h1>
      <p className="mt-1.5 text-muted-foreground">{t.login.subtitle}</p>

      <form noValidate onSubmit={onSubmit} className="mt-7 space-y-5">
        {problem && <FormAlert>{problem}</FormAlert>}
        <Field label={t.login.email} error={errors.email}>
          {(control) => (
            <TextInput
              {...control}
              ref={emailRef}
              type="email"
              inputMode="email"
              autoComplete="username"
              autoCapitalize="none"
              spellCheck={false}
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          )}
        </Field>
        <div>
          <Field label={t.login.password} error={errors.password}>
            {(control) => (
              <PasswordInput
                {...control}
                ref={passwordRef}
                autoComplete="current-password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
              />
            )}
          </Field>
          <div className="mt-1 flex justify-end">
            <Link to="/forgot-password" className="btn-quiet text-[0.9375rem] text-muted-foreground">
              {t.login.forgot}
            </Link>
          </div>
        </div>
        <Button type="submit" block loading={pending} loadingText={t.login.submitting}>
          {t.login.submit}
        </Button>
      </form>

      <p className="mt-8 border-t border-border pt-5 text-[0.9375rem] text-muted-foreground">
        {t.login.noAccount}{" "}
        <Link to="/register" className="btn-quiet font-semibold">
          {t.login.register}
        </Link>
      </p>
    </>
  );
}
