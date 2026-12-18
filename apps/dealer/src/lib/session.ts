import { API_ROOT } from '@/lib/config';
import type { AuthResponse } from '@/types/auth';

/**
 * The signed-in dealer's session as this device keeps it, and its renewal. The access token lasts a
 * day; the refresh token that comes with it renews it (POST /auth/refresh) shortly before it runs out,
 * or when the API refuses it, so a dealer who comes back every day, or from an email link, is not sent
 * to the sign-in screen. Ported from the carrier app's src/lib/api.ts.
 *
 * The access token keeps its old key, so a session stored before renewal existed still works until it
 * runs out; having no refresh token, it then ends as it always did.
 */
export const TOKEN_KEY = 'car_analytics_token';
export const USER_KEY = 'car_analytics_user';
const REFRESH_KEY = 'car_analytics_refresh_token';
const EXPIRES_KEY = 'car_analytics_token_expires_at';

/** Renew this long before the access token runs out, so it cannot expire on its way to the API. */
const RENEW_BEFORE_MS = 60_000;

export interface StoredSession {
  accessToken: string;
  /** When the access token runs out, by this device's clock (from expires_in); null when unknown. */
  expiresAt: number | null;
  refreshToken: string | null;
  userId: string | null;
}

/** The session is over: signed out, or it could not be renewed. Reported once; callers render nothing. */
export class SessionExpiredError extends Error {
  constructor() {
    super('Session expired');
    this.name = 'SessionExpiredError';
  }
}

/** The API could not renew the session just now (offline, 5xx, 429). The session stays; a later request tries again. */
export class RenewalUnavailableError extends Error {
  constructor() {
    super('Session renewal unavailable');
    this.name = 'RenewalUnavailableError';
  }
}

export const readSession = (): StoredSession | null => {
  try {
    const accessToken = localStorage.getItem(TOKEN_KEY);
    if (!accessToken) return null;
    const expiresAt = Number(localStorage.getItem(EXPIRES_KEY));
    let userId: string | null = null;
    try {
      userId = JSON.parse(localStorage.getItem(USER_KEY) ?? 'null')?.user_id ?? null;
    } catch {
      userId = null;
    }
    return {
      accessToken,
      expiresAt: Number.isFinite(expiresAt) && expiresAt > 0 ? expiresAt : null,
      refreshToken: localStorage.getItem(REFRESH_KEY),
      userId,
    };
  } catch {
    return null;
  }
};

/** Stores the tokens of a sign-in or renewal. The user record (USER_KEY) is the caller's. */
export const storeTokens = (auth: AuthResponse) => {
  localStorage.setItem(TOKEN_KEY, auth.access_token);
  if (auth.refresh_token) {
    localStorage.setItem(REFRESH_KEY, auth.refresh_token);
  } else {
    localStorage.removeItem(REFRESH_KEY);
  }
  if (auth.expires_in > 0) {
    localStorage.setItem(EXPIRES_KEY, String(Date.now() + auth.expires_in * 1000));
  } else {
    localStorage.removeItem(EXPIRES_KEY);
  }
};

export const clearStoredSession = () => {
  for (const key of [TOKEN_KEY, USER_KEY, REFRESH_KEY, EXPIRES_KEY]) {
    try {
      localStorage.removeItem(key);
    } catch {
      // Nothing stored, nothing to clear.
    }
  }
};

export const expiresSoon = (session: StoredSession): boolean =>
  session.expiresAt !== null && Date.now() >= session.expiresAt - RENEW_BEFORE_MS;

let renewal: Promise<StoredSession> | null = null;

/**
 * Swaps the refresh token for a new pair. One renewal at a time: this tab's requests share it, and
 * other tabs wait for it on a Web Lock and then find the renewed session already stored. Each refresh
 * token works once, and sending one twice after the API's 60-second grace ends the session.
 *
 * Rejects with SessionExpiredError when the session is over (no refresh token, or the API refused it)
 * and with RenewalUnavailableError when the API could not be asked.
 */
export const renewSession = (stale: StoredSession): Promise<StoredSession> => {
  renewal ??= withRenewalLock(() => renew(stale)).finally(() => {
    renewal = null;
  });
  return renewal;
};

const withRenewalLock = (task: () => Promise<StoredSession>): Promise<StoredSession> => {
  // Browsers without Web Locks rely on the API's grace period alone, which covers tabs renewing together.
  const locks: LockManager | undefined = typeof navigator === 'undefined' ? undefined : navigator.locks;
  return locks ? locks.request('dealer-session-renewal', task) : task();
};

const renew = async (stale: StoredSession): Promise<StoredSession> => {
  const current = readSession();
  // Signed out, or into another account, while this request waited: there is nothing to renew.
  if (!current || current.userId !== stale.userId) throw new SessionExpiredError();
  // Renewed meanwhile, by another tab or an earlier request of this one.
  if (current.accessToken !== stale.accessToken && !expiresSoon(current)) return current;
  if (!current.refreshToken) throw new SessionExpiredError();

  let response: Response;
  try {
    response = await fetch(`${API_ROOT}/auth/refresh`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
      body: JSON.stringify({ refreshToken: current.refreshToken }),
    });
  } catch {
    throw new RenewalUnavailableError();
  }
  // Expired, revoked (signed out, password changed) or already used: the session is over.
  if (response.status === 400 || response.status === 401) throw new SessionExpiredError();
  if (!response.ok) throw new RenewalUnavailableError();

  const auth = (await response.json()) as AuthResponse;
  // Signed out, or into another account, while the renewal was on its way: do not bring it back.
  if (readSession()?.userId !== auth.user_id) throw new SessionExpiredError();
  storeTokens(auth);
  return readSession() as StoredSession;
};

/** Ends the session on the server too, so the refresh token left on this device is worthless. Never waits. */
export const endServerSession = (refreshToken: string) => {
  fetch(`${API_ROOT}/auth/logout`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
    body: JSON.stringify({ refreshToken }),
    keepalive: true,
  }).catch(() => {
    // Offline: the session still ends on its own once it goes unused (60 days).
  });
};
