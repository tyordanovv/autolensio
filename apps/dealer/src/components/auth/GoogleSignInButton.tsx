import { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { GOOGLE_CLIENT_ID } from '@/lib/config';

/** The slice of Google Identity Services (accounts.google.com/gsi/client) used here. */
interface GoogleAccountsId {
  initialize: (config: {
    client_id: string;
    callback: (response: { credential: string }) => void;
    ux_mode?: 'popup' | 'redirect';
    auto_select?: boolean;
    cancel_on_tap_outside?: boolean;
    context?: 'signin' | 'signup' | 'use';
    itp_support?: boolean;
  }) => void;
  renderButton: (parent: HTMLElement, options: Record<string, unknown>) => void;
}

declare global {
  interface Window {
    google?: { accounts?: { id?: GoogleAccountsId } };
  }
}

const GIS_SRC = 'https://accounts.google.com/gsi/client';
let gisLoader: Promise<GoogleAccountsId> | null = null;

/** Loads the Google Identity Services script once per page. */
const loadGis = (): Promise<GoogleAccountsId> => {
  const ready = window.google?.accounts?.id;
  if (ready) return Promise.resolve(ready);
  if (!gisLoader) {
    gisLoader = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = GIS_SRC;
      script.async = true;
      script.defer = true;
      script.onload = () => {
        const id = window.google?.accounts?.id;
        if (id) resolve(id);
        else reject(new Error('Google Identity Services did not initialise'));
      };
      script.onerror = () => {
        gisLoader = null; // allow a retry on the next mount (e.g. after an ad blocker is paused)
        reject(new Error('Could not load Google Identity Services'));
      };
      document.head.appendChild(script);
    });
  }
  return gisLoader;
};

interface GoogleSignInButtonProps {
  /** Receives the Google ID token, to be sent to POST /auth/google. */
  onCredential: (credential: string) => void;
  /** Wording of Google's button: "Sign in with Google" / "Sign up with Google". */
  mode: 'signin' | 'signup';
  disabled?: boolean;
}

/**
 * Google's own rendered button (its branding rules require it), in popup mode so the dealer never
 * leaves the form. Renders nothing when VITE_GOOGLE_CLIENT_ID is not set.
 */
const GoogleSignInButton = ({ onCredential, mode, disabled = false }: GoogleSignInButtonProps) => {
  const { t, i18n } = useTranslation();
  const containerRef = useRef<HTMLDivElement>(null);
  const callbackRef = useRef(onCredential);
  callbackRef.current = onCredential;
  const [unavailable, setUnavailable] = useState(false);

  useEffect(() => {
    if (!GOOGLE_CLIENT_ID) return;
    let cancelled = false;
    loadGis()
      .then((gis) => {
        const container = containerRef.current;
        if (cancelled || !container) return;
        gis.initialize({
          client_id: GOOGLE_CLIENT_ID,
          callback: (response) => callbackRef.current(response.credential),
          ux_mode: 'popup',
          auto_select: false,
          cancel_on_tap_outside: true,
          context: mode,
          itp_support: true,
        });
        container.innerHTML = '';
        gis.renderButton(container, {
          type: 'standard',
          theme: 'outline',
          size: 'large',
          shape: 'rectangular',
          text: mode === 'signup' ? 'signup_with' : 'signin_with',
          logo_alignment: 'center',
          // Google caps the width at 400px and needs a number, not "100%".
          width: Math.min(400, Math.max(200, Math.floor(container.getBoundingClientRect().width) || 320)),
          locale: i18n.language,
        });
        setUnavailable(false);
      })
      .catch(() => {
        if (!cancelled) setUnavailable(true);
      });
    return () => {
      cancelled = true;
    };
  }, [mode, i18n.language]);

  if (!GOOGLE_CLIENT_ID) return null;

  return (
    <div>
      <div
        ref={containerRef}
        data-testid="google-signin-button"
        aria-disabled={disabled}
        className={`flex justify-center min-h-[44px] w-full ${disabled ? 'pointer-events-none opacity-60' : ''}`}
      />
      {unavailable && (
        <p className="text-xs text-muted-foreground text-center mt-2">{t('login.googleUnavailable')}</p>
      )}
    </div>
  );
};

export default GoogleSignInButton;
