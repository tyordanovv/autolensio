import { useI18n } from "@/lib/i18n";

/** Shown until we have checked the company. It explains the missing label; nothing is blocked. */
export function VerificationNotice() {
  const { t } = useI18n();
  return (
    <div className="card p-4 sm:p-5">
      <p className="flex items-center gap-2.5 font-display text-[1.0625rem] font-semibold leading-snug">
        {/* A hollow node, as on the rail: not there yet. */}
        <span aria-hidden="true" className="h-2.5 w-2.5 shrink-0 rounded-full border-2 border-muted-foreground" />
        {t.company.pendingTitle}
      </p>
      <p className="mt-1.5 text-[0.9375rem] leading-snug text-muted-foreground">{t.company.pendingText}</p>
    </div>
  );
}
