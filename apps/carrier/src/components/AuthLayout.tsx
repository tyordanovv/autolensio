import { Outlet, useLocation } from "react-router-dom";
import { cn } from "@/lib/cn";
import { SUPPORT_EMAIL } from "@/lib/config";
import { useI18n } from "@/lib/i18n";
import { PRIVACY_URL, TERMS_URL } from "@/lib/legal";
import { Logo } from "./brand";
import { ExternalLink } from "./ui";

/*
 * Sign-in, registration and the email-link screens. On a desktop the ink band on the left says
 * what this is, on the same rail as the cards: the two live steps lit, loads from dealers hollow
 * and marked "Скоро". On a phone the band shrinks to a header so the form starts above the fold.
 */

function BrandSteps() {
  const { t } = useI18n();
  const steps = t.brand.steps;
  return (
    <ol className="mt-10">
      {steps.map((step, i) => {
        const last = i === steps.length - 1;
        const nextIsSoon = steps[i + 1]?.soon ?? false;
        return (
          <li key={step.title} className={cn("relative pl-8", !last && "pb-7")}>
            {!last &&
              (nextIsSoon ? (
                // Towards a step that is not live yet: a dashed, unlit line.
                <span
                  aria-hidden="true"
                  className="absolute -bottom-[0.45rem] left-[5px] top-[1.2rem] border-l-2 border-dashed border-band-foreground/20"
                />
              ) : (
                <span aria-hidden="true" className="absolute -bottom-[0.45rem] left-[5px] top-[1.2rem] w-[2px] bg-band-foreground/15">
                  <span className="rail-fill absolute inset-0 origin-top bg-band-signal" />
                </span>
              ))}
            <span
              aria-hidden="true"
              className={cn(
                "absolute left-0 top-[0.45rem] h-3 w-3 rounded-full border-2",
                step.soon ? "border-band-muted" : "border-band-signal bg-band-signal",
                !step.soon && i > 0 && "rail-node-late",
              )}
            />
            <p className="flex flex-wrap items-center gap-2.5 font-display text-[1.1875rem] font-semibold leading-snug">
              {step.title}
              {step.soon && <span className="tag tag-soon text-band-muted">{t.common.soon}</span>}
            </p>
            <p className="mt-1 text-[0.9375rem] leading-snug text-band-muted">{step.text}</p>
          </li>
        );
      })}
    </ol>
  );
}

export function AuthLayout() {
  const { t, lang, setLang } = useI18n();
  const location = useLocation();
  const other = lang === "bg" ? "en" : "bg";

  return (
    <div className="flex min-h-dvh flex-col lg:grid lg:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
      <aside className="bg-band text-band-foreground">
        <div className="flex flex-col px-5 pb-6 pt-5 sm:px-10 lg:sticky lg:top-0 lg:h-dvh lg:px-12 lg:py-10">
          <Logo onInk className="text-band-foreground" />
          <p className="mt-3 max-w-[28rem] text-[0.9375rem] leading-snug text-band-muted lg:hidden">{t.brand.mobileIntro}</p>
          <div className="mt-auto hidden lg:block">
            <p className="flex items-center gap-3 font-display text-[0.9375rem] font-semibold text-band-muted">
              <span aria-hidden="true" className="h-px w-8 bg-band-muted/60" />
              {t.brand.eyebrow}
            </p>
            <p className="mt-4 max-w-[30rem] font-display text-[clamp(2rem,2.9vw,2.75rem)] font-semibold leading-[1.05]">
              {t.brand.headline}
            </p>
            <p className="mt-4 max-w-[28rem] leading-snug text-band-muted">{t.brand.intro}</p>
            <BrandSteps />
          </div>
        </div>
      </aside>

      <div className="flex flex-1 flex-col">
        <main className="flex flex-1 flex-col justify-center px-5 py-8 sm:px-10 lg:px-16 lg:py-12">
          <div key={location.pathname} className="page-enter w-full max-w-[27rem]">
            <Outlet />
          </div>
        </main>
        <footer className="border-t border-border px-5 py-3 sm:px-10 lg:px-16">
          <nav aria-label={t.common.footerNav} className="flex flex-wrap items-center gap-x-5 text-[0.9375rem] text-muted-foreground">
            <ExternalLink href={TERMS_URL} className="inline-flex min-h-11 items-center hover:text-foreground">
              {t.common.terms}
            </ExternalLink>
            <ExternalLink href={PRIVACY_URL} className="inline-flex min-h-11 items-center hover:text-foreground">
              {t.common.privacy}
            </ExternalLink>
            <a href={`mailto:${SUPPORT_EMAIL}`} className="inline-flex min-h-11 items-center hover:text-foreground">
              {SUPPORT_EMAIL}
            </a>
            <button
              type="button"
              lang={other}
              onClick={() => setLang(other)}
              className="ml-auto inline-flex min-h-11 items-center font-medium text-foreground underline decoration-border underline-offset-4 hover:decoration-current"
            >
              {t.common.otherLanguage}
            </button>
          </nav>
        </footer>
      </div>
    </div>
  );
}
