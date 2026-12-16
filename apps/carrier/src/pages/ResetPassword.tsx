import { useRef, useState, type FormEvent } from "react";
import { useSearchParams } from "react-router-dom";
import { Button, ButtonLink, Field, FormAlert, PasswordInput } from "@/components/ui";
import { ApiError, errorMessage } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { useI18n } from "@/lib/i18n";
import { usePageTitle } from "@/lib/usePageTitle";
import { PASSWORD_MAX, PASSWORD_MIN } from "@/lib/validation";

/** The link from the "new password" email. */
export default function ResetPassword() {
  const { t } = useI18n();
  const { resetPassword } = useAuth();
  usePageTitle(t.reset.title);
  const [params] = useSearchParams();
  const token = params.get("token");
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [errors, setErrors] = useState<{ password?: string; confirm?: string }>({});
  const [problem, setProblem] = useState<string | null>(null);
  const [outcome, setOutcome] = useState<"done" | "invalid" | null>(token ? null : "invalid");
  const [pending, setPending] = useState(false);
  const passwordRef = useRef<HTMLInputElement>(null);
  const confirmRef = useRef<HTMLInputElement>(null);

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const next: typeof errors = {};
    if (password.length < PASSWORD_MIN) next.password = password ? t.validation.passwordShort : t.validation.required;
    else if (confirm !== password) next.confirm = t.reset.mismatch;
    setErrors(next);
    setProblem(null);
    if (next.password) return passwordRef.current?.focus();
    if (next.confirm) return confirmRef.current?.focus();
    if (!token) return;

    setPending(true);
    try {
      await resetPassword(token, password);
      setOutcome("done");
    } catch (error) {
      if (error instanceof ApiError && error.code === "INVALID_OR_EXPIRED_TOKEN") setOutcome("invalid");
      else setProblem(errorMessage(error, t));
    } finally {
      setPending(false);
    }
  };

  return (
    <>
      <h1 className="text-[clamp(2rem,6vw,2.5rem)]">{t.reset.title}</h1>
      {outcome === "done" && (
        <div className="mt-5 space-y-6">
          <FormAlert tone="info">{t.reset.done}</FormAlert>
          <ButtonLink to="/login">{t.reset.toLogin}</ButtonLink>
        </div>
      )}
      {outcome === "invalid" && (
        <div className="mt-5 space-y-6">
          <FormAlert>{token ? t.reset.invalid : t.reset.missing}</FormAlert>
          <ButtonLink to="/forgot-password">{t.reset.requestNew}</ButtonLink>
        </div>
      )}
      {outcome === null && (
        <form noValidate onSubmit={onSubmit} className="mt-7 space-y-5">
          {problem && <FormAlert>{problem}</FormAlert>}
          <Field label={t.reset.password} hint={t.register.passwordHint} error={errors.password}>
            {(control) => (
              <PasswordInput
                {...control}
                ref={passwordRef}
                autoComplete="new-password"
                maxLength={PASSWORD_MAX}
                value={password}
                onChange={(event) => setPassword(event.target.value)}
              />
            )}
          </Field>
          <Field label={t.reset.confirm} error={errors.confirm}>
            {(control) => (
              <PasswordInput
                {...control}
                ref={confirmRef}
                autoComplete="new-password"
                maxLength={PASSWORD_MAX}
                value={confirm}
                onChange={(event) => setConfirm(event.target.value)}
              />
            )}
          </Field>
          <Button type="submit" block loading={pending} loadingText={t.reset.submitting}>
            {t.reset.submit}
          </Button>
        </form>
      )}
    </>
  );
}
