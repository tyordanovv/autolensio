import { API_ROOT } from "./config";

/**
 * The one way this app talks to the API. JSON in and out, errors as ApiError carrying the API's
 * ErrorResponse code (`error`), message and per-field messages (`details.errors`), and the session
 * kept alive: an access token lasts a day, so its refresh token renews it before it runs out, or
 * when the API refuses it, and a carrier who uses the app every day never sees the sign-in screen.
 */

/** POST /auth/login, GET /auth/verify-email and POST /auth/refresh. Snake case, as the API sends it. */
export interface AuthResponse {
  access_token: string;
  /** Seconds the access token is valid for. */
  expires_in: number;
  token_type: string;
  user_id: string;
  email: string;
  account_type: "DEALER" | "CARRIER";
  created_at: string;
  next_path?: string | null;
  /** Renews the session through POST /auth/refresh. Each one works once; the answer brings the next. */
  refresh_token?: string | null;
}

/** The signed-in session, as this device keeps it. */
export interface Session {
  accessToken: string;
  /** When the access token runs out, by this device's clock: taken from expires_in, so a clock set wrong does not matter. */
  expiresAt: number;
  refreshToken: string | null;
  userId: string;
}

export function toSession(auth: AuthResponse): Session {
  return {
    accessToken: auth.access_token,
    expiresAt: Date.now() + auth.expires_in * 1000,
    refreshToken: auth.refresh_token ?? null,
    userId: auth.user_id,
  };
}

const SESSION_KEY = "tovar_session";

// Set only when localStorage refuses the write (some private modes): the session then lives in
// this tab's memory. Otherwise localStorage is the truth, so a sign-out in another tab applies here.
let memorySession: Session | null = null;

function parseSession(raw: string | null): Session | null {
  if (!raw) return null;
  try {
    const value: unknown = JSON.parse(raw);
    if (!value || typeof value !== "object") return null;
    const { accessToken, expiresAt, refreshToken, userId } = value as Record<string, unknown>;
    if (typeof accessToken !== "string" || typeof expiresAt !== "number" || typeof userId !== "string") return null;
    return { accessToken, expiresAt, refreshToken: typeof refreshToken === "string" ? refreshToken : null, userId };
  } catch {
    return null;
  }
}

export const sessionStore = {
  key: SESSION_KEY,
  /** Reads a stored value, such as a `storage` event's newValue. */
  parse: parseSession,
  get(): Session | null {
    if (memorySession !== null) return memorySession;
    try {
      return parseSession(localStorage.getItem(SESSION_KEY));
    } catch {
      return null;
    }
  },
  set(session: Session) {
    try {
      localStorage.setItem(SESSION_KEY, JSON.stringify(session));
      memorySession = null;
    } catch {
      memorySession = session;
    }
  },
  clear() {
    memorySession = null;
    try {
      localStorage.removeItem(SESSION_KEY);
    } catch {
      // Nothing stored, nothing to clear.
    }
  },
};

export class ApiError extends Error {
  readonly status: number;
  /** The API's error code (e.g. EMAIL_ALREADY_EXISTS), "NETWORK" when the request never arrived. */
  readonly code: string;
  readonly fieldErrors: Record<string, string>;

  constructor(status: number, code: string, message: string, fieldErrors: Record<string, string> = {}) {
    super(message || code || `HTTP ${status}`);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

/** The session is gone (signed out, or it could not be renewed). Already reported once; callers render nothing. */
export class SessionExpiredError extends Error {
  constructor() {
    super("Session expired");
    this.name = "SessionExpiredError";
  }
}

let sessionExpiredHandler: (() => void) | null = null;

/** AuthProvider registers what "the session ended" means: clear state, toast, back to sign-in. */
export function setSessionExpiredHandler(handler: (() => void) | null) {
  sessionExpiredHandler = handler;
}

/**
 * Ends the session that failed. Several requests can find it dead at once: only the first one
 * clears it and reports it. A newer session stored meanwhile (another sign-in) is left alone.
 */
function expireSession(failed: Session) {
  if (sessionStore.get()?.accessToken !== failed.accessToken) return;
  sessionStore.clear();
  sessionExpiredHandler?.();
}

export interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  /** Send the session token. Default true; the sign-in, registration and password-reset calls turn it off. */
  auth?: boolean;
  /**
   * For calls where 401/403 can mean "the password in this body is wrong" (change password)
   * rather than "the session is dead". Those come back as ApiError; a JWT_* code still ends the session.
   */
  allowAuthError?: boolean;
  signal?: AbortSignal;
  /** Let the request finish after the page is gone (sign-out). */
  keepalive?: boolean;
}

async function readError(response: Response): Promise<ApiError> {
  let code = "";
  let message = "";
  let fieldErrors: Record<string, string> = {};
  try {
    const data = JSON.parse(await response.text());
    if (data && typeof data === "object") {
      code = typeof data.error === "string" ? data.error : "";
      message = typeof data.message === "string" ? data.message : "";
      const errors = data.details?.errors;
      if (errors && typeof errors === "object") fieldErrors = errors as Record<string, string>;
    }
  } catch {
    // Empty or non-JSON body (e.g. Spring Security's bare 403): the status says enough.
  }
  return new ApiError(response.status, code, message, fieldErrors);
}

async function send(path: string, options: RequestOptions, accessToken: string | null): Promise<Response> {
  const { method = "GET", body, signal, keepalive } = options;
  const headers: Record<string, string> = { Accept: "application/json" };
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  try {
    return await fetch(`${API_ROOT}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      signal,
      keepalive,
    });
  } catch (error) {
    if (signal?.aborted) throw error;
    throw new ApiError(0, "NETWORK", "Network error");
  }
}

/** Renew this long before the access token runs out, so it cannot expire on its way to the API. */
const RENEW_BEFORE_MS = 60_000;

function expiresSoon(session: Session): boolean {
  return Date.now() >= session.expiresAt - RENEW_BEFORE_MS;
}

let renewal: Promise<Session> | null = null;

/**
 * Swaps the refresh token for a new pair. One renewal at a time: this tab's requests share it, and
 * other tabs wait for it on a Web Lock and then find the renewed session already stored (sending
 * the same refresh token twice, after the API's grace period, would end the session).
 */
function renewSession(stale: Session): Promise<Session> {
  renewal ??= withRenewalLock(() => renew(stale)).finally(() => {
    renewal = null;
  });
  return renewal;
}

function withRenewalLock(task: () => Promise<Session>): Promise<Session> {
  // Browsers without Web Locks rely on the API's grace period alone, which covers tabs renewing together.
  const locks: LockManager | undefined = typeof navigator === "undefined" ? undefined : navigator.locks;
  return locks ? locks.request("tovar-session-renewal", task) : task();
}

async function renew(stale: Session): Promise<Session> {
  const current = sessionStore.get();
  // Signed out, or into another account, while this request waited: there is nothing to renew.
  if (!current || current.userId !== stale.userId) throw new SessionExpiredError();
  // Renewed meanwhile, by another tab or an earlier request of this one.
  if (current.accessToken !== stale.accessToken && !expiresSoon(current)) return current;
  if (!current.refreshToken) {
    expireSession(current);
    throw new SessionExpiredError();
  }

  const response = await send("/auth/refresh", { method: "POST", body: { refreshToken: current.refreshToken } }, null);
  if (!response.ok) {
    const error = await readError(response);
    // Expired, revoked (signed out, password changed) or already used: the session is over.
    // A 5xx or a 429 is not, and the next request tries again.
    if (response.status === 400 || response.status === 401) {
      expireSession(current);
      throw new SessionExpiredError();
    }
    throw error;
  }
  const next = toSession((await response.json()) as AuthResponse);
  // Signed out while the renewal was on its way: do not bring the session back.
  if (sessionStore.get()?.userId !== next.userId) throw new SessionExpiredError();
  sessionStore.set(next);
  return next;
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { auth = true, allowAuthError = false } = options;

  let session: Session | null = null;
  let response: Response;
  if (auth) {
    session = sessionStore.get();
    if (!session) throw new SessionExpiredError();
    if (expiresSoon(session)) session = await renewSession(session);
    response = await send(path, options, session.accessToken);
    // This device judged the token fresh, but the API has the last word (a clock changed, a signing
    // key replaced). The filter refused it before the endpoint ran, so sending again is safe.
    if (response.status === 401 && (await readError(response.clone())).code.startsWith("JWT_")) {
      session = await renewSession(session);
      response = await send(path, options, session.accessToken);
    }
  } else {
    response = await send(path, options, null);
  }

  if (!response.ok) {
    const error = await readError(response);
    if (session && (response.status === 401 || response.status === 403)) {
      const sessionProblem = !allowAuthError || error.code === "" || error.code.startsWith("JWT_");
      if (sessionProblem) {
        expireSession(session);
        throw new SessionExpiredError();
      }
    }
    throw error;
  }

  // 204, and the 200s with no body (password endpoints).
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Ends the session on the server as well, so the refresh token it leaves behind on this device is worthless. */
export function endServerSession(refreshToken: string): Promise<void> {
  return api<void>("/auth/logout", { method: "POST", body: { refreshToken }, auth: false, keepalive: true }).catch(() => {
    // Offline: the session still ends on its own once it goes unused (60 days).
  });
}

/** Turns any failure into one sentence for a toast or form banner. */
export function errorMessage(
  error: unknown,
  t: { common: { errorGeneric: string; errorNetwork: string; errorRateLimit: string } },
): string {
  if (error instanceof ApiError) {
    if (error.code === "NETWORK") return t.common.errorNetwork;
    if (error.status === 429) return t.common.errorRateLimit;
  }
  return t.common.errorGeneric;
}
