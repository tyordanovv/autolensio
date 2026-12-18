import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import {
  AuthResponse, User, AuthenticateUserRequest, RegisterUserRequest, ErrorResponse,
  GoogleSignInResponse, GoogleSignInOutcome, GoogleRegisterRequest,
} from '@/types/auth';
import { toast } from 'sonner';
import { API_ROOT } from '@/lib/config';
import {
  SessionExpiredError, RenewalUnavailableError, USER_KEY, clearStoredSession, endServerSession, expiresSoon,
  readSession, renewSession, storeTokens, type StoredSession,
} from '@/lib/session';
import i18n from '@/i18n';

export { SessionExpiredError, RenewalUnavailableError };

const API_LOGIN_URL = `${API_ROOT}/auth/login`;
const API_REGISTER_URL = `${API_ROOT}/auth/register`;
const API_VERIFY_EMAIL_URL = `${API_ROOT}/auth/verify-email`;
const API_GOOGLE_URL = `${API_ROOT}/auth/google`;
const API_GOOGLE_REGISTER_URL = `${API_ROOT}/auth/google/register`;

interface AuthContextType {
  user: User | null;
  token: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (credentials: AuthenticateUserRequest) => Promise<void>;
  register: (credentials: RegisterUserRequest) => Promise<void>;
  /** Resolves to where the backend wants the user next (null = the default page). */
  verifyEmail: (token: string) => Promise<string | null>;
  /**
   * Hands a Google ID token to the backend. Starts the session when the account exists; otherwise
   * resolves with what the completion form needs.
   */
  googleSignIn: (credential: string) => Promise<GoogleSignInOutcome>;
  /** Completes a Google sign-up and starts the session. Resolves to where onboarding continues. */
  googleRegister: (request: GoogleRegisterRequest) => Promise<string | null>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

const clearStoredAuth = clearStoredSession;

// Global logout handler – set by AuthProvider so authFetch can trigger it
let globalLogout: (() => void) | null = null;

/** True when a rejection came from an expired session, which authFetch has already reported. */
export const isSessionExpiredError = (error: unknown): boolean => error instanceof SessionExpiredError;

// Several queries can fail with 401 at once; only the first one logs out and toasts.
let sessionExpiryHandled = false;

const handleSessionExpired = () => {
  if (sessionExpiryHandled) return;
  sessionExpiryHandled = true;

  clearStoredAuth();
  globalLogout?.();
  toast.error(i18n.t('session.expiredTitle'), {
    id: 'session-expired',
    description: i18n.t('session.expiredDescription'),
    position: 'bottom-center',
  });
};

export class AuthApiError extends Error {
  code?: string;
  fieldErrors?: Record<string, string>;
  constructor(message: string, code?: string, fieldErrors?: Record<string, string>) {
    super(message);
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

const extractAuthError = async (response: Response, fallback: string): Promise<AuthApiError> => {
  let message = fallback;
  let code: string | undefined;
  let fieldErrors: Record<string, string> | undefined;
  try {
    const errorData: ErrorResponse = await response.json();
    message = errorData.message || errorData.error || message;
    code = errorData.error;
    const errors = errorData.details?.errors;
    if (errors && typeof errors === 'object' && Object.keys(errors).length > 0) {
      fieldErrors = errors;
    }
  } catch {}
  return new AuthApiError(message, code, fieldErrors);
};

const handleAuthResponse = async (response: Response): Promise<AuthResponse> => {
  if (!response.ok) {
    throw await extractAuthError(response, 'Authentication failed');
  }
  return response.json();
};

const persistAuth = (authResponse: AuthResponse): { token: string; user: User } => {
  storeTokens(authResponse);
  const userData: User = {
    user_id: authResponse.user_id,
    email: authResponse.email,
    created_at: authResponse.created_at,
  };
  localStorage.setItem(USER_KEY, JSON.stringify(userData));
  return { token: authResponse.access_token, user: userData };
};

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<User | null>(null);
  const [token, setToken] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const queryClient = useQueryClient();

  const logout = useCallback(() => {
    // An explicit sign-out also ends the session on the server. After an expiry the tokens are already gone.
    const refreshToken = readSession()?.refreshToken;
    clearStoredAuth();
    if (refreshToken) endServerSession(refreshToken);
    setToken(null);
    setUser(null);
    // Drop data and error states of the previous session so nothing stale renders on next login
    queryClient.clear();
  }, [queryClient]);

  const startSession = useCallback((authResponse: AuthResponse) => {
    // A carrier's token would only meet 403s from the dealer API: their trips live in the
    // carriers' app, which the login and verify pages link to on this code.
    if (authResponse.account_type === 'CARRIER') {
      throw new AuthApiError('This is a carrier account', 'CARRIER_ACCOUNT');
    }
    const { token, user } = persistAuth(authResponse);
    sessionExpiryHandled = false;
    setToken(token);
    setUser(user);
  }, []);

  // Register the global logout so authFetch can use it
  useEffect(() => {
    globalLogout = logout;
    return () => { globalLogout = null; };
  }, [logout]);

  useEffect(() => {
    const stored = readSession();
    const storedUser = localStorage.getItem(USER_KEY);
    if (stored && storedUser) {
      sessionExpiryHandled = false;
      setToken(stored.accessToken);
      setUser(JSON.parse(storedUser));
    }
    setIsLoading(false);
  }, []);

  const login = useCallback(async (credentials: AuthenticateUserRequest) => {
    const response = await fetch(API_LOGIN_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
      body: JSON.stringify(credentials),
    });
    const authResponse = await handleAuthResponse(response);
    startSession(authResponse);
  }, [startSession]);

  const register = useCallback(async (credentials: RegisterUserRequest) => {
    const response = await fetch(API_REGISTER_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
      body: JSON.stringify(credentials),
    });
    // Register returns 201 + message only — the session starts after email verification,
    // so there is no token to persist here.
    if (!response.ok) {
      throw await extractAuthError(response, 'Registration failed');
    }
  }, []);

  const verifyEmail = useCallback(async (verificationToken: string) => {
    const response = await fetch(`${API_VERIFY_EMAIL_URL}?token=${encodeURIComponent(verificationToken)}`, {
      headers: { 'ngrok-skip-browser-warning': 'true' },
    });
    const authResponse = await handleAuthResponse(response);
    startSession(authResponse);
    return authResponse.next_path ?? null;
  }, [startSession]);

  const googleSignIn = useCallback(async (credential: string): Promise<GoogleSignInOutcome> => {
    const response = await fetch(API_GOOGLE_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
      body: JSON.stringify({ credential }),
    });
    if (!response.ok) {
      throw await extractAuthError(response, 'Google sign-in failed');
    }
    const result: GoogleSignInResponse = await response.json();
    if (result.status === 'AUTHENTICATED') {
      startSession(result.auth);
      return {
        status: 'AUTHENTICATED',
        nextPath: result.auth.next_path ?? null,
        link: result.account_link ?? 'ALREADY_LINKED',
      };
    }
    return {
      status: 'REGISTRATION_REQUIRED',
      signupToken: result.signup_token,
      email: result.email,
      firstName: result.first_name ?? '',
      lastName: result.last_name ?? '',
    };
  }, [startSession]);

  const googleRegister = useCallback(async (request: GoogleRegisterRequest) => {
    const response = await fetch(API_GOOGLE_REGISTER_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
      body: JSON.stringify(request),
    });
    // Unlike password registration, Google has already proven the email: the account is active
    // and the session starts right away.
    const authResponse = await handleAuthResponse(response);
    startSession(authResponse);
    return authResponse.next_path ?? null;
  }, [startSession]);

  return (
    <AuthContext.Provider value={{
      user, token, isAuthenticated: !!token, isLoading, login, register, verifyEmail, googleSignIn, googleRegister, logout,
    }}>
      {children}
    </AuthContext.Provider>
  );
};

export const useAuth = () => {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
};

export const getAuthHeaders = (): HeadersInit => {
  const token = readSession()?.accessToken;
  return {
    'Content-Type': 'application/json',
    'ngrok-skip-browser-warning': 'true',
    ...(token && { Authorization: `Bearer ${token}` }),
  };
};

/** JWT_EXPIRED, JWT_INVALID, ...: the API refused the token itself, not what the request asked for. */
const isJwtErrorBody = async (response: Response): Promise<boolean> => {
  try {
    const body = await response.clone().json();
    return typeof body?.error === 'string' && body.error.startsWith('JWT_');
  } catch {
    return false;
  }
};

/** The caller's request with the session's current access token, which a renewal may have replaced. */
const withToken = (init: RequestInit | undefined, session: StoredSession | null): RequestInit | undefined => {
  if (!session) return init;
  const headers = new Headers(init?.headers);
  if (!headers.has('Authorization')) return init;
  headers.set('Authorization', `Bearer ${session.accessToken}`);
  return { ...init, headers };
};

/** Renews the session, or ends it (once, with the toast) when it cannot be renewed any more. */
const renewOrEnd = async (session: StoredSession): Promise<StoredSession> => {
  try {
    return await renewSession(session);
  } catch (error) {
    if (error instanceof SessionExpiredError) handleSessionExpired();
    throw error;
  }
};

interface AuthFetchOptions {
  /**
   * Set for endpoints where a 401/403 can mean "the credentials in this request body are wrong"
   * rather than "the session is dead" (e.g. change-password). Those responses are handed back to
   * the caller to render inline; an explicit JWT_EXPIRED body still ends the session.
   */
  allowAuthError?: boolean;
}

/**
 * Wrapper around fetch for authenticated API calls (send `getAuthHeaders()`). It keeps the session
 * alive: an access token about to run out is renewed first, and one the API refuses as expired is
 * renewed and the request sent once more (the API refused it before the endpoint ran, so that is
 * safe). A 401/403 after that means the session is over, so it clears it, shows a single toast and
 * throws SessionExpiredError: ProtectedRoute then redirects to /login. Callers never receive a
 * response for those statuses, so no page can render an auth failure as inline content.
 *
 * When the API cannot renew just now (offline, 5xx), a token still valid is used as is, and a
 * refused one throws RenewalUnavailableError without ending the session.
 */
export const authFetch = async (
  input: RequestInfo | URL,
  init?: RequestInit,
  options?: AuthFetchOptions,
): Promise<Response> => {
  let session = readSession();
  if (session && expiresSoon(session) && session.refreshToken) {
    try {
      session = await renewOrEnd(session);
    } catch (error) {
      if (!(error instanceof RenewalUnavailableError)) throw error;
      // Not yet expired: try the token we have; the API decides.
    }
  }

  let response = await fetch(input, withToken(init, session));

  if (response.status === 401 && session?.refreshToken && (await isJwtErrorBody(response))) {
    session = await renewOrEnd(session);
    response = await fetch(input, withToken(init, session));
  }

  if (response.status === 401 || response.status === 403) {
    if (!options?.allowAuthError || (await isJwtErrorBody(response))) {
      handleSessionExpired();
      throw new SessionExpiredError();
    }
  }

  return response;
};
