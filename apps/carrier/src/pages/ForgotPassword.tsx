import { useRef, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { Button, Field, FormAlert, TextInput } from "@/components/ui";
import { errorMessage } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { useI18n } from "@/lib/i18n";
import { usePageTitle } from "@/lib/usePageTitle";
import { isEmail } from "@/lib/validation";

/** Always answers the same way, so it never tells anyone which emails have an account. */
export default function ForgotPassword() {
  const { t } = useI18n();
  const { forgotPassword } = useAuth();
  usePageTitle(t.forgot.title);
  const [email, setEmail] = useState("");
  const [error, setError] = useState<string>();
  const [problem, setProblem] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const [sent, setSent] = useState(false);
  const ref = useRef<HTMLInputElement>(null);

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const invalid = !email.trim() ? t.validation.required : !isEmail(email) ? t.validation.email : undefined;
    setError(invalid);
    setProblem(null);
    if (invalid) return ref.current?.focus();
    setPending(true);
    try {
      await forgotPassword(email);
      setSent(true);
    } catch (failure) {
      setProblem(errorMessage(failure, t));
    } finally {
      setPending(false);
    }
  };

  return (
    <>
      <h1 className="text-[clamp(2rem,6vw,2.5rem)]">{t.forgot.title}</h1>
      {sent ? (
        <div className="mt-5">
          <FormAlert tone="info">{t.forgot.sent}</FormAlert>
        </div>
      ) : (
        <>
          <p className="mt-1.5 text-muted-foreground">{t.forgot.subtitle}</p>
          <form noValidate onSubmit={onSubmit} className="mt-7 space-y-5">
            {problem && <FormAlert>{problem}</FormAlert>}
            <Field label={t.forgot.email} error={error}>
              {(control) => (
                <TextInput
                  {...control}
                  ref={ref}
                  type="email"
                  inputMode="email"
                  autoComplete="email"
                  autoCapitalize="none"
                  spellCheck={false}
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                />
              )}
            </Field>
            <Button type="submit" block loading={pending} loadingText={t.forgot.submitting}>
              {t.forgot.submit}
            </Button>
          </form>
        </>
      )}
      <p className="mt-8 border-t border-border pt-5">
        <Link to="/login" className="btn-quiet">
          ← {t.forgot.back}
        </Link>
      </p>
    </>
  );
}
