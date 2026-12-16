import { Navigate, Outlet, useLocation } from "react-router-dom";
import { SessionExpiredError } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { DEALER_APP_URL } from "@/lib/config";
import { useI18n } from "@/lib/i18n";
import { useMe } from "@/lib/profile";
import { AppShell } from "./AppShell";
import { Logo } from "./brand";
import { Button, LoadError, Splash } from "./ui";

type FromState = { from?: string } | null;

/** Sign-in and registration: a signed-in carrier goes where they were headed, or to their trips. */
export function GuestOnly() {
  const { userId } = useAuth();
  const location = useLocation();
  if (userId) {
    const from = (location.state as FromState)?.from;
    return <Navigate to={from && from.startsWith("/") ? from : "/trips"} replace />;
  }
  return <Outlet />;
}

/**
 * Everything behind sign-in. The profile decides it: only a CARRIER account gets in. Sign-in
 * already turns dealers away, so the dealer screen here covers a session from before that.
 */
export function RequireCarrier() {
  const { userId } = useAuth();
  const location = useLocation();
  const { t } = useI18n();
  const me = useMe();

  if (!userId) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  if (me.isPending || me.error instanceof SessionExpiredError) {
    return (
      <AppShell>
        <Splash />
      </AppShell>
    );
  }
  if (me.isError) {
    return (
      <AppShell>
        <LoadError message={t.common.errorGeneric} onRetry={() => void me.refetch()} />
      </AppShell>
    );
  }
  if (me.data.accountType !== "CARRIER") return <WrongApp />;
  return (
    <AppShell>
      <Outlet />
    </AppShell>
  );
}

function WrongApp() {
  const { t } = useI18n();
  const { logout } = useAuth();
  return (
    <div className="mx-auto flex min-h-dvh max-w-form flex-col justify-center px-5 py-10">
      <Logo />
      <h1 className="mt-8 text-[clamp(1.75rem,5vw,2.25rem)]">{t.wrongApp.title}</h1>
      <p className="mt-2 text-muted-foreground">{t.wrongApp.text}</p>
      <div className="mt-6 flex flex-col gap-3 sm:flex-row">
        <a href={`${DEALER_APP_URL}/login`} className="btn btn-primary">
          {t.wrongApp.link} →
        </a>
        <Button variant="secondary" onClick={logout}>
          {t.wrongApp.signOut}
        </Button>
      </div>
    </div>
  );
}
