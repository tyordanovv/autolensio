import { Logo } from "@/components/brand";
import { ButtonLink } from "@/components/ui";
import { useI18n } from "@/lib/i18n";
import { usePageTitle } from "@/lib/usePageTitle";

export default function NotFound() {
  const { t } = useI18n();
  usePageTitle(t.notFound.title);
  return (
    <div className="mx-auto flex min-h-dvh max-w-form flex-col justify-center px-5 py-10">
      <Logo />
      <h1 className="mt-8 text-[clamp(1.875rem,5vw,2.375rem)]">{t.notFound.title}</h1>
      <ButtonLink to="/trips" variant="secondary" className="mt-6 self-start">
        {t.notFound.link}
      </ButtonLink>
    </div>
  );
}
