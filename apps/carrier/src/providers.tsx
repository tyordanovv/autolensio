import type { ReactNode } from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { domAnimation, LazyMotion, MotionConfig } from "motion/react";
import { Toaster } from "sonner";
import { ApiError, SessionExpiredError } from "./lib/api";
import { AuthProvider } from "./lib/auth";
import { LanguageProvider, type Language } from "./lib/i18n";

export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        // Retry a dropped connection or a 5xx, never a dead session or a request the API refused.
        retry: (failures, error) =>
          failures < 2 &&
          !(error instanceof SessionExpiredError) &&
          !(error instanceof ApiError && error.status >= 400 && error.status < 500),
      },
      mutations: { retry: false },
    },
  });
}

/** Rail nodes stand in for sonner's icons: a lit node for done, a hollow red one for a problem. */
const node = (className: string) => <span aria-hidden="true" className={`block h-2.5 w-2.5 rounded-full border-2 ${className}`} />;
const TOAST_ICONS = {
  success: node("border-band-signal bg-band-signal"),
  error: node("border-band-danger"),
  info: node("border-band-muted"),
  warning: node("border-band-muted"),
};

/** Everything a screen needs around it. The app and the tests mount the same stack. */
export function Providers({
  children,
  queryClient,
  language,
}: {
  children: ReactNode;
  queryClient: QueryClient;
  language?: Language;
}) {
  return (
    <QueryClientProvider client={queryClient}>
      <LanguageProvider initial={language}>
        <AuthProvider>
          {/* strict: only the light `m` components, the full `motion` ones would throw. */}
          <LazyMotion features={domAnimation} strict>
            {/* Under reduced motion, Motion drops transforms and keeps the fades. */}
            <MotionConfig reducedMotion="user">{children}</MotionConfig>
          </LazyMotion>
          <Toaster
            position="top-center"
            icons={TOAST_ICONS}
            toastOptions={{
              style: {
                background: "hsl(var(--band))",
                color: "hsl(var(--band-foreground))",
                border: "none",
                borderRadius: "var(--radius-card)",
                fontFamily: "var(--font-sans)",
                fontSize: "0.9375rem",
                lineHeight: "1.4",
              },
            }}
          />
        </AuthProvider>
      </LanguageProvider>
    </QueryClientProvider>
  );
}
