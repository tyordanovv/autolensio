import { useRef, useState, type FormEvent, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { Button, ButtonLink, Checkbox, ExternalLink, Field, FormAlert, PasswordInput, TextInput } from "@/components/ui";
import { ApiError, errorMessage } from "@/lib/api";
import { useAuth, type RegisterInput } from "@/lib/auth";
import { useI18n } from "@/lib/i18n";
import { PRIVACY_URL, TERMS_URL } from "@/lib/legal";
import type { Messages } from "@/lib/messages";
import { usePageTitle } from "@/lib/usePageTitle";
import { isEmail, isValidName, isValidPhone, PASSWORD_MAX, PASSWORD_MIN } from "@/lib/validation";

type FieldName = Exclude<keyof RegisterInput, "marketingConsent"> | "terms";
type Errors = Partial<Record<FieldName, string>>;

// Top to bottom, so the first error found is the first one on screen.
const ORDER: FieldName[] = [
  "companyName", "companyCity", "companyEik", "firstName", "lastName", "phone", "email", "password", "terms",
];

function validate(form: RegisterInput, terms: boolean, t: Messages): Errors {
  const v = t.validation;
  const errors: Errors = {};
  if (!form.companyName.trim()) errors.companyName = v.required;
  if (!form.companyCity.trim()) errors.companyCity = v.required;
  if (!isValidName(form.firstName)) errors.firstName = form.firstName.trim() ? v.nameLength : v.required;
  if (!isValidName(form.lastName)) errors.lastName = form.lastName.trim() ? v.nameLength : v.required;
  if (!isValidPhone(form.phone)) errors.phone = form.phone.trim() ? v.phone : v.required;
  if (!form.email.trim()) errors.email = v.required;
  else if (!isEmail(form.email)) errors.email = v.email;
  if (form.password.length < PASSWORD_MIN) errors.password = form.password ? v.passwordShort : v.required;
  if (!terms) errors.terms = v.terms;
  return errors;
}

/** The API's field names are ours; its English messages are not shown, ours are. */
function serverFieldErrors(error: ApiError, t: Messages): Errors {
  const v = t.validation;
  const messages: Partial<Record<FieldName, string>> = {
    companyName: v.required, companyCity: v.required, companyEik: v.required, firstName: v.nameLength,
    lastName: v.nameLength, phone: v.phone, email: v.email, password: v.passwordShort,
  };
  const errors: Errors = {};
  for (const field of Object.keys(error.fieldErrors)) {
    if (field in messages) errors[field as FieldName] = messages[field as FieldName];
  }
  return errors;
}

const EMPTY: RegisterInput = {
  companyName: "", companyCity: "", companyEik: "", firstName: "", lastName: "", phone: "", email: "", password: "",
  marketingConsent: true,
};

export default function Register() {
  const { t } = useI18n();
  const { register } = useAuth();
  usePageTitle(t.register.title);
  const [form, setForm] = useState<RegisterInput>(EMPTY);
  const [terms, setTerms] = useState(false);
  const [errors, setErrors] = useState<Errors>({});
  const [problem, setProblem] = useState<ReactNode>(null);
  const [pending, setPending] = useState(false);
  const [sentTo, setSentTo] = useState<string | null>(null);
  const refs = useRef(new Map<FieldName, HTMLInputElement | null>());
  const r = (name: FieldName) => (el: HTMLInputElement | null) => void refs.current.set(name, el);

  const set = (name: keyof RegisterInput) => (event: { target: { value: string } }) =>
    setForm((f) => ({ ...f, [name]: event.target.value }));

  const focusFirst = (found: Errors) => {
    const first = ORDER.find((name) => found[name]);
    if (first) refs.current.get(first)?.focus();
  };

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    const found = validate(form, terms, t);
    setErrors(found);
    setProblem(null);
    if (Object.keys(found).length > 0) return focusFirst(found);

    setPending(true);
    try {
      await register(form);
      setSentTo(form.email.trim());
      window.scrollTo({ top: 0 });
    } catch (error) {
      if (error instanceof ApiError && error.code === "EMAIL_ALREADY_EXISTS") {
        setErrors({ email: t.validation.emailExists });
        focusFirst({ email: "x" });
      } else if (error instanceof ApiError && error.code === "EMAIL_REGISTERED_WITH_GOOGLE") {
        setErrors({ email: t.validation.emailGoogle });
        focusFirst({ email: "x" });
      } else if (error instanceof ApiError && error.code === "VALIDATION_ERROR" && /terms/i.test(error.message)) {
        setProblem(t.validation.termsOutdated);
      } else if (error instanceof ApiError && Object.keys(error.fieldErrors).length > 0) {
        const fromServer = serverFieldErrors(error, t);
        setErrors(fromServer);
        setProblem(t.validation.summary);
        focusFirst(fromServer);
      } else {
        setProblem(errorMessage(error, t));
      }
    } finally {
      setPending(false);
    }
  };

  if (sentTo) {
    return (
      <div role="status">
        <h1 className="text-[clamp(2rem,6vw,2.5rem)]">{t.register.sentTitle}</h1>
        <p className="mt-3 text-[1.0625rem]">{t.register.sentText(sentTo)}</p>
        <p className="mt-3 text-[0.9375rem] text-muted-foreground">{t.register.sentHint}</p>
        <ButtonLink to="/login" variant="secondary" className="mt-7">
          {t.register.toLogin}
        </ButtonLink>
      </div>
    );
  }

  const section = "min-w-0 space-y-4 border-t border-border pt-5";
  const legend = "mb-1 font-display text-[1.25rem] font-semibold";

  return (
    <>
      <h1 className="text-[clamp(2rem,6vw,2.5rem)]">{t.register.title}</h1>
      <p className="mt-1.5 text-muted-foreground">{t.register.subtitle}</p>

      <form noValidate onSubmit={onSubmit} className="mt-7 space-y-7">
        <fieldset className={section}>
          <legend className={`${legend} float-left w-full`}>{t.register.companySection}</legend>
          <Field label={t.register.companyName} error={errors.companyName} className="clear-left">
            {(c) => (
              <TextInput {...c} ref={r("companyName")} value={form.companyName} onChange={set("companyName")}
                placeholder={t.register.companyNamePlaceholder} autoComplete="organization" maxLength={255} />
            )}
          </Field>
          <Field label={t.register.companyCity} error={errors.companyCity}>
            {(c) => (
              <TextInput {...c} ref={r("companyCity")} value={form.companyCity} onChange={set("companyCity")}
                placeholder={t.register.companyCityPlaceholder} autoComplete="address-level2" maxLength={100} />
            )}
          </Field>
          <Field label={t.register.companyEik} optional hint={t.register.companyEikHint} error={errors.companyEik}>
            {(c) => (
              <TextInput {...c} ref={r("companyEik")} value={form.companyEik} onChange={set("companyEik")}
                inputMode="numeric" autoComplete="off" maxLength={20} className="max-w-[14rem]" />
            )}
          </Field>
        </fieldset>

        <fieldset className={section}>
          <legend className={`${legend} float-left w-full`}>{t.register.contactSection}</legend>
          <div className="clear-left grid gap-4 sm:grid-cols-2">
            <Field label={t.register.firstName} error={errors.firstName}>
              {(c) => (
                <TextInput {...c} ref={r("firstName")} value={form.firstName} onChange={set("firstName")}
                  autoComplete="given-name" maxLength={20} />
              )}
            </Field>
            <Field label={t.register.lastName} error={errors.lastName}>
              {(c) => (
                <TextInput {...c} ref={r("lastName")} value={form.lastName} onChange={set("lastName")}
                  autoComplete="family-name" maxLength={20} />
              )}
            </Field>
          </div>
          <Field label={t.register.phone} hint={t.register.phoneHint} error={errors.phone}>
            {(c) => (
              <TextInput {...c} ref={r("phone")} value={form.phone} onChange={set("phone")} type="tel"
                inputMode="tel" autoComplete="tel" maxLength={30} />
            )}
          </Field>
        </fieldset>

        <fieldset className={section}>
          <legend className={`${legend} float-left w-full`}>{t.register.accountSection}</legend>
          <Field label={t.register.email} error={errors.email} className="clear-left">
            {(c) => (
              <TextInput {...c} ref={r("email")} value={form.email} onChange={set("email")} type="email"
                inputMode="email" autoComplete="email" autoCapitalize="none" spellCheck={false} maxLength={255} />
            )}
          </Field>
          <Field label={t.register.password} hint={t.register.passwordHint} error={errors.password}>
            {(c) => (
              <PasswordInput {...c} ref={r("password")} value={form.password} onChange={set("password")}
                autoComplete="new-password" maxLength={PASSWORD_MAX} />
            )}
          </Field>
        </fieldset>

        <div className="space-y-2 border-t border-border pt-5">
          <Checkbox checked={terms} onChange={setTerms} error={errors.terms} inputRef={r("terms")}>
            {t.register.termsPrefix}
            <ExternalLink href={TERMS_URL} className="font-semibold underline underline-offset-4">
              {t.register.termsLink}
            </ExternalLink>
            {t.register.termsAnd}
            <ExternalLink href={PRIVACY_URL} className="font-semibold underline underline-offset-4">
              {t.register.privacyLink}
            </ExternalLink>
            {t.register.termsSuffix}
          </Checkbox>
          <Checkbox
            checked={form.marketingConsent}
            onChange={(checked) => setForm((f) => ({ ...f, marketingConsent: checked }))}
          >
            {t.register.marketing}
          </Checkbox>
        </div>

        {problem && <FormAlert>{problem}</FormAlert>}
        <Button type="submit" block loading={pending} loadingText={t.register.submitting}>
          {t.register.submit}
        </Button>
      </form>

      <p className="mt-8 border-t border-border pt-5 text-[0.9375rem] text-muted-foreground">
        {t.register.haveAccount}{" "}
        <Link to="/login" className="btn-quiet font-semibold">
          {t.register.login}
        </Link>
      </p>
    </>
  );
}
