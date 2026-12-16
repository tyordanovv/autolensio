import { useId, useRef, useState, type FormEvent, type ReactNode } from "react";
import { Link } from "react-router-dom";
import { toast } from "sonner";
import { Button, Checkbox, Field, FormAlert, PasswordInput, QuietButton, Splash, TextInput } from "@/components/ui";
import { VerificationNotice } from "@/components/panels";
import { ApiError, errorMessage, SessionExpiredError } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { useI18n, type Language } from "@/lib/i18n";
import { useChangePassword, useMarketingConsent, useMe, useUpdateCompany, type Me } from "@/lib/profile";
import { usePageTitle } from "@/lib/usePageTitle";
import { isValidPhone, PASSWORD_MAX, PASSWORD_MIN } from "@/lib/validation";

function Section({ title, children, aside }: { title: string; children: ReactNode; aside?: ReactNode }) {
  const id = useId();
  return (
    <section aria-labelledby={id} className="border-t border-border pt-6">
      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
        <h2 id={id} className="text-[1.375rem]">
          {title}
        </h2>
        {aside}
      </div>
      <div className="mt-3">{children}</div>
    </section>
  );
}

const silent = (error: unknown) => error instanceof SessionExpiredError;

function CompanyForm({ me }: { me: Me }) {
  const { t } = useI18n();
  const update = useUpdateCompany();
  const [form, setForm] = useState({
    companyName: me.companyName ?? "",
    companyCity: me.companyCity ?? "",
    companyEik: me.companyEik ?? "",
    phone: me.phone ?? "",
  });
  const [errors, setErrors] = useState<Partial<Record<keyof typeof form, string>>>({});
  const [problem, setProblem] = useState<string | null>(null);
  const refs = useRef(new Map<string, HTMLInputElement | null>());
  const r = (name: string) => (el: HTMLInputElement | null) => void refs.current.set(name, el);
  const set = (name: keyof typeof form) => (event: { target: { value: string } }) =>
    setForm((f) => ({ ...f, [name]: event.target.value }));

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    const found: typeof errors = {};
    if (!form.companyName.trim()) found.companyName = t.validation.required;
    if (!form.companyCity.trim()) found.companyCity = t.validation.required;
    if (!isValidPhone(form.phone)) found.phone = form.phone.trim() ? t.validation.phone : t.validation.required;
    setErrors(found);
    setProblem(null);
    const first = (["companyName", "companyCity", "phone"] as const).find((name) => found[name]);
    if (first) return refs.current.get(first)?.focus();

    update.mutate(form, {
      onSuccess: (saved) =>
        saved.verificationReset
          ? toast(t.profile.verificationReset, { duration: 8000 })
          : toast.success(t.profile.saved),
      onError: (error) => {
        if (!silent(error)) setProblem(errorMessage(error, t));
      },
    });
  };

  return (
    <form noValidate onSubmit={onSubmit} className="space-y-4">
      <p className="text-[0.9375rem] text-muted-foreground">{t.profile.companyText}</p>
      <Field label={t.register.companyName} error={errors.companyName}>
        {(c) => <TextInput {...c} ref={r("companyName")} value={form.companyName} onChange={set("companyName")} autoComplete="organization" maxLength={255} />}
      </Field>
      <Field label={t.register.companyCity} error={errors.companyCity}>
        {(c) => <TextInput {...c} ref={r("companyCity")} value={form.companyCity} onChange={set("companyCity")} autoComplete="address-level2" maxLength={100} />}
      </Field>
      <Field label={t.register.companyEik} optional error={errors.companyEik} hint={me.carrierVerified ? t.profile.identityHint : t.register.companyEikHint}>
        {(c) => <TextInput {...c} value={form.companyEik} onChange={set("companyEik")} inputMode="numeric" autoComplete="off" maxLength={20} className="max-w-[14rem]" />}
      </Field>
      <Field label={t.register.phone} hint={t.register.phoneHint} error={errors.phone}>
        {(c) => <TextInput {...c} ref={r("phone")} value={form.phone} onChange={set("phone")} type="tel" inputMode="tel" autoComplete="tel" maxLength={30} />}
      </Field>
      {problem && <FormAlert>{problem}</FormAlert>}
      <Button type="submit" variant="secondary" loading={update.isPending} loadingText={t.profile.saving}>
        {t.profile.save}
      </Button>
    </form>
  );
}

function PasswordForm({ onDone }: { onDone: () => void }) {
  const { t } = useI18n();
  const change = useChangePassword();
  const [current, setCurrent] = useState("");
  const [next, setNext] = useState("");
  const [errors, setErrors] = useState<{ current?: string; next?: string }>({});
  const [problem, setProblem] = useState<string | null>(null);
  const currentRef = useRef<HTMLInputElement>(null);
  const nextRef = useRef<HTMLInputElement>(null);

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    const found: typeof errors = {};
    if (!current) found.current = t.validation.required;
    if (next.length < PASSWORD_MIN) found.next = next ? t.validation.passwordShort : t.validation.required;
    setErrors(found);
    setProblem(null);
    if (found.current) return currentRef.current?.focus();
    if (found.next) return nextRef.current?.focus();

    change.mutate(
      { currentPassword: current, newPassword: next },
      {
        onSuccess: () => {
          toast.success(t.profile.passwordChanged);
          onDone();
        },
        onError: (error) => {
          if (error instanceof ApiError && error.code === "INVALID_CURRENT_PASSWORD") {
            setErrors({ current: t.profile.wrongPassword });
            currentRef.current?.focus();
          } else if (!silent(error)) setProblem(errorMessage(error, t));
        },
      },
    );
  };

  return (
    <form noValidate onSubmit={onSubmit} className="space-y-4">
      <Field label={t.profile.currentPassword} error={errors.current}>
        {(c) => <PasswordInput {...c} ref={currentRef} autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} />}
      </Field>
      <Field label={t.profile.newPassword} hint={t.register.passwordHint} error={errors.next}>
        {(c) => <PasswordInput {...c} ref={nextRef} autoComplete="new-password" maxLength={PASSWORD_MAX} value={next} onChange={(e) => setNext(e.target.value)} />}
      </Field>
      {problem && <FormAlert>{problem}</FormAlert>}
      <div className="flex flex-wrap items-center gap-4">
        <Button type="submit" variant="secondary" loading={change.isPending} loadingText={t.profile.saving}>
          {t.profile.save}
        </Button>
        <QuietButton onClick={onDone}>{t.common.cancel}</QuietButton>
      </div>
    </form>
  );
}

function LanguageChoice() {
  const { t, lang, setLang } = useI18n();
  const options: { value: Language; label: string }[] = [
    { value: "bg", label: "Български" },
    { value: "en", label: "English" },
  ];
  return (
    <div role="radiogroup" aria-label={t.profile.languageTitle} className="flex gap-2">
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="radio"
          aria-checked={lang === option.value}
          lang={option.value}
          onClick={() => setLang(option.value)}
          className="chip"
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}

export default function Profile() {
  const { t } = useI18n();
  const { logout } = useAuth();
  usePageTitle(t.profile.title);
  const me = useMe();
  const marketing = useMarketingConsent();
  const [changingPassword, setChangingPassword] = useState(false);

  if (!me.data) return <Splash />;
  const data = me.data;
  const name = [data.firstName, data.lastName].filter(Boolean).join(" ");

  return (
    <div className="page-enter max-w-form">
      <p className="text-sm text-muted-foreground">{t.profile.eyebrow}</p>
      <h1 className="page-title mt-1">{t.profile.title}</h1>

      <div className="mt-8 space-y-8">
        <Section
          title={t.profile.companyTitle}
          aside={data.carrierVerified ? <span className="tag tag-blue">{t.company.verified}</span> : undefined}
        >
          {!data.carrierVerified && (
            <div className="mb-5">
              <VerificationNotice />
            </div>
          )}
          <CompanyForm me={data} />
        </Section>

        <Section title={t.profile.accountTitle}>
          <dl className="divide-y divide-border rounded-card border border-border bg-card">
            {name && (
              <div className="flex flex-wrap justify-between gap-x-4 px-4 py-3">
                <dt className="text-muted-foreground">{t.profile.name}</dt>
                <dd className="font-medium">{name}</dd>
              </div>
            )}
            <div className="flex flex-wrap justify-between gap-x-4 px-4 py-3">
              <dt className="text-muted-foreground">{t.profile.email}</dt>
              <dd className="min-w-0 break-all font-medium">{data.email}</dd>
            </div>
          </dl>
        </Section>

        <Section title={t.profile.passwordTitle}>
          {!data.hasPassword ? (
            <p className="text-[0.9375rem] text-muted-foreground">
              {t.profile.noPassword}{" "}
              <Link to="/forgot-password" className="btn-quiet font-semibold text-foreground">
                {t.profile.setPassword}
              </Link>
            </p>
          ) : changingPassword ? (
            <PasswordForm onDone={() => setChangingPassword(false)} />
          ) : (
            <Button variant="secondary" onClick={() => setChangingPassword(true)}>
              {t.profile.changePassword}
            </Button>
          )}
        </Section>

        <Section title={t.profile.emailsTitle}>
          <Checkbox
            checked={data.marketingConsent}
            onChange={(checked) =>
              marketing.mutate(checked, {
                onSuccess: () => toast.success(t.profile.emailsSaved, { id: "emails-saved" }),
                onError: (error) => {
                  if (!silent(error)) toast.error(errorMessage(error, t));
                },
              })
            }
          >
            {t.profile.marketing}
            <span className="mt-0.5 block text-sm text-muted-foreground">{t.profile.marketingHint}</span>
          </Checkbox>
        </Section>

        <Section title={t.profile.languageTitle}>
          <LanguageChoice />
        </Section>

        <div className="border-t border-border pt-5">
          <QuietButton onClick={logout}>{t.profile.signOut}</QuietButton>
        </div>
      </div>
    </div>
  );
}
