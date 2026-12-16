import { useEffect, useId, useRef, type ReactNode } from "react";
import { useI18n } from "@/lib/i18n";

/*
 * A panel over the trips list, from the right on wide screens and full screen on phones, like the
 * demo's "Публикувай свободни места". It is a native modal <dialog>, so the browser traps focus,
 * closes it on Esc (which we turn into onClose, the route change) and hands focus back.
 */
export function Sheet({
  eyebrow,
  title,
  onClose,
  children,
}: {
  eyebrow: string;
  title: string;
  onClose: () => void;
  /** The body; a form inside lays out its own scrolling area and footer (see SheetBody, SheetFooter). */
  children: ReactNode;
}) {
  const { t } = useI18n();
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog || dialog.open) return;
    if (typeof dialog.showModal === "function") dialog.showModal();
    else dialog.setAttribute("open", "");
  }, []);

  return (
    <dialog
      ref={ref}
      className="sheet"
      aria-labelledby={titleId}
      onCancel={(event) => {
        // React passes a nested dialog's cancel (the delete confirmation's Esc) up to here too.
        if (event.target !== ref.current) return;
        event.preventDefault();
        onClose();
      }}
      onClick={(event) => {
        // A tap on the backdrop lands on the dialog element itself.
        if (event.target === ref.current) onClose();
      }}
    >
      <div className="flex h-full flex-col">
        <header className="flex items-start justify-between gap-4 border-b border-border px-5 pb-4 pt-5 sm:px-6">
          <div className="min-w-0">
            <p className="text-sm text-muted-foreground">{eyebrow}</p>
            <h2 id={titleId} className="mt-0.5 text-[1.625rem] font-bold">
              {title}
            </h2>
          </div>
          <button type="button" onClick={onClose} aria-label={t.common.close} className="close-btn -mr-2 -mt-1">
            <span className="glyph-close" aria-hidden="true" />
          </button>
        </header>
        {children}
      </div>
    </dialog>
  );
}

export function SheetBody({ children }: { children: ReactNode }) {
  return <div className="min-h-0 flex-1 overflow-y-auto overscroll-contain px-5 py-5 sm:px-6">{children}</div>;
}

export function SheetFooter({ children }: { children: ReactNode }) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 border-t border-border bg-card px-5 pb-[max(0.875rem,env(safe-area-inset-bottom))] pt-3.5 sm:px-6">
      {children}
    </div>
  );
}
