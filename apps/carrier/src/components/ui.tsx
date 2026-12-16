import {
  forwardRef,
  useId,
  useState,
  type ButtonHTMLAttributes,
  type InputHTMLAttributes,
  type ReactNode,
  type Ref,
} from "react";
import { Link, type LinkProps } from "react-router-dom";
import { cn } from "@/lib/cn";
import { useI18n } from "@/lib/i18n";

/*
 * The handful of primitives every screen is built from. Buttons are ranked by importance (one
 * primary per screen, then secondary, then quiet text), never coloured by meaning; the one
 * exception is the confirm inside a delete dialog.
 */

type ButtonVariant = "primary" | "secondary" | "danger";

// Spelled out in full: Tailwind keeps only the class names it can find written in the source.
const VARIANT_CLASS: Record<ButtonVariant, string> = {
  primary: "btn-primary",
  secondary: "btn-secondary",
  danger: "btn-danger",
};

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  /** Shows a spinner and this text, and blocks repeat presses. */
  loading?: boolean;
  loadingText?: string;
  block?: boolean;
}

export const Button = forwardRef<HTMLButtonElement, ButtonProps>(function Button(
  { variant = "primary", loading = false, loadingText, block = false, className, children, disabled, type = "button", ...rest },
  ref,
) {
  return (
    <button
      ref={ref}
      type={type}
      className={cn("btn", VARIANT_CLASS[variant], block && "w-full", className)}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...rest}
    >
      {loading ? (
        <>
          <span className="spinner h-4 w-4" aria-hidden="true" />
          {loadingText ?? children}
        </>
      ) : (
        children
      )}
    </button>
  );
});

export function ButtonLink({
  variant = "primary",
  block = false,
  className,
  ...rest
}: LinkProps & { variant?: Exclude<ButtonVariant, "danger">; block?: boolean }) {
  return <Link className={cn("btn", VARIANT_CLASS[variant], block && "w-full", className)} {...rest} />;
}

export function QuietButton({
  danger = false,
  className,
  type = "button",
  ...rest
}: ButtonHTMLAttributes<HTMLButtonElement> & { danger?: boolean }) {
  return <button type={type} className={cn("btn-quiet", danger && "is-danger", className)} {...rest} />;
}

export function QuietLink({ className, ...rest }: LinkProps) {
  return <Link className={cn("btn-quiet", className)} {...rest} />;
}

export interface FieldControlProps {
  id: string;
  "aria-describedby"?: string;
  "aria-invalid"?: true;
}

interface FieldProps {
  label: ReactNode;
  hint?: ReactNode;
  error?: string;
  optional?: boolean;
  className?: string;
  children: (control: FieldControlProps) => ReactNode;
}

/** Label above, the control, then its error and hint, all wired to the control for screen readers. */
export function Field({ label, hint, error, optional = false, className, children }: FieldProps) {
  const { t } = useI18n();
  const id = useId();
  const errorId = error ? `${id}-error` : undefined;
  const hintId = hint ? `${id}-hint` : undefined;
  const describedBy = [errorId, hintId].filter(Boolean).join(" ") || undefined;

  return (
    <div className={className}>
      <label htmlFor={id} className="field-label">
        {label}
        {optional && <span className="font-sans font-normal text-muted-foreground"> ({t.common.optional})</span>}
      </label>
      {children({ id, "aria-describedby": describedBy, "aria-invalid": error ? true : undefined })}
      {error && (
        <p id={errorId} className="field-error">
          {error}
        </p>
      )}
      {hint && (
        <p id={hintId} className="field-hint">
          {hint}
        </p>
      )}
    </div>
  );
}

export const TextInput = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement>>(function TextInput(
  { className, ...rest },
  ref,
) {
  return <input ref={ref} className={cn("input", className)} {...rest} />;
});

/** A password field with a text toggle to show what was typed: phones make typos easy. */
export const PasswordInput = forwardRef<HTMLInputElement, Omit<InputHTMLAttributes<HTMLInputElement>, "type">>(
  function PasswordInput({ className, ...rest }, ref) {
    const { t } = useI18n();
    const [visible, setVisible] = useState(false);
    return (
      <span className="relative block">
        <input
          ref={ref}
          type={visible ? "text" : "password"}
          autoCapitalize="none"
          autoCorrect="off"
          spellCheck={false}
          className={cn("input pr-[5.5rem]", className)}
          {...rest}
        />
        <button
          type="button"
          onClick={() => setVisible((v) => !v)}
          aria-label={visible ? t.common.hidePassword : t.common.showPassword}
          aria-pressed={visible}
          className="absolute inset-y-1 right-1 rounded-[0.375rem] px-3 font-display text-[0.9375rem] font-semibold text-muted-foreground hover:text-foreground"
        >
          {visible ? t.common.hide : t.common.show}
        </button>
      </span>
    );
  },
);

export function Checkbox({
  checked,
  onChange,
  children,
  error,
  describedBy,
  inputRef,
}: {
  checked: boolean;
  onChange: (checked: boolean) => void;
  children: ReactNode;
  error?: string;
  describedBy?: string;
  inputRef?: Ref<HTMLInputElement>;
}) {
  const id = useId();
  const errorId = error ? `${id}-error` : undefined;
  return (
    <div>
      <label htmlFor={id} className="flex cursor-pointer items-start gap-3 py-1 text-[0.9375rem] leading-snug">
        <input
          ref={inputRef}
          id={id}
          type="checkbox"
          className="checkbox"
          checked={checked}
          onChange={(event) => onChange(event.target.checked)}
          aria-invalid={error ? true : undefined}
          aria-describedby={[errorId, describedBy].filter(Boolean).join(" ") || undefined}
        />
        <span>{children}</span>
      </label>
      {error && (
        <p id={errorId} className="field-error pl-8">
          {error}
        </p>
      )}
    </div>
  );
}

/** A form-level message. Errors interrupt (role=alert); confirmations wait their turn (role=status). */
export function FormAlert({ tone = "error", children }: { tone?: "error" | "info"; children: ReactNode }) {
  return (
    <div
      role={tone === "error" ? "alert" : "status"}
      className={cn(
        "rounded-control border px-4 py-3 text-[0.9375rem] leading-snug text-foreground",
        tone === "error" ? "border-destructive/50 bg-destructive/[0.06]" : "border-border bg-muted",
      )}
    >
      {children}
    </div>
  );
}

export function Spinner({ className, label }: { className?: string; label?: string }) {
  return <span className={cn("spinner", className)} role={label ? "status" : undefined} aria-label={label} />;
}

/** Full-area wait state while the session or a page's first data loads. */
export function Splash() {
  const { t } = useI18n();
  return (
    <div className="flex min-h-[50vh] flex-1 items-center justify-center text-muted-foreground">
      <Spinner className="h-6 w-6" label={t.common.loading} />
    </div>
  );
}

/** A load that failed: what happened and a way to try again. */
export function LoadError({ message, onRetry }: { message: string; onRetry: () => void }) {
  const { t } = useI18n();
  return (
    <div className="card flex flex-col items-start gap-3 p-5" role="alert">
      <p className="text-[0.9375rem]">{message}</p>
      <Button variant="secondary" onClick={onRetry}>
        {t.common.retry}
      </Button>
    </div>
  );
}

/** Opens in a new tab: the legal pages live on the dealer app. */
export function ExternalLink({ href, children, className }: { href: string; children: ReactNode; className?: string }) {
  return (
    <a href={href} target="_blank" rel="noopener noreferrer" className={className}>
      {children}
    </a>
  );
}
