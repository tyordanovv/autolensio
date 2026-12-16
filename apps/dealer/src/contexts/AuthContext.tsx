import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import {
  AuthResponse, User, AuthenticateUserRequest, RegisterUserRequest, ErrorResponse,
  GoogleSignInResponse, GoogleSignInOutcome, GoogleRegisterRequest,
} from '@/types/auth';
import { toast } from 'sonner';
import { API_ROOT } from '@/lib/config';
import i18n from '@/i18n';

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

const TOKEN_KEY = 'car_analytics_token';
const USER_KEY = 'car_analytics_user';

const clearStoredAuth = () => {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
};

// Global logout handler – set by AuthProvider so authFetch can trigger it
let globalLogout: (() => void) | null = null;

/** Thrown by authFetch when the session is no longer valid. Callers should not render this. */
export class SessionExpiredError extends Error {
  constructor() {
    super('Session expired');
    this.name = 'SessionExpiredError';
  }
}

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
  localStorage.setItem(TOKEN_KEY, authResponse.access_token);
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
    clearStoredAuth();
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
    const storedToken = localStorage.getItem(TOKEN_KEY);
    const storedUser = localStorage.getItem(USER_KEY);
    if (storedToken && storedUser) {
      sessionExpiryHandled = false;
      setToken(storedToken);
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
  const token = localStorage.getItem(TOKEN_KEY);
  return {
    'Content-Type': 'application/json',
    'ngrok-skip-browser-warning': 'true',
    ...(token && { Authorization: `Bearer ${token}` }),
  };
};

const isJwtExpiredBody = async (response: Response): Promise<boolean> => {
  try {
    const body = await response.clone().json();
    return body?.error === 'JWT_EXPIRED';
  } catch {
    return false;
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
 * Wrapper around fetch for authenticated API calls. A 401/403 means the token is missing,
 * expired or rejected, so it clears the session, shows a single toast and throws
 * SessionExpiredError — ProtectedRoute then redirects to /login. Callers never receive a
 * response for those statuses, so no page can render an auth failure as inline content.
 */
export const authFetch = async (
  input: RequestInfo | URL,
  init?: RequestInit,
  options?: AuthFetchOptions,
): Promise<Response> => {
  const response = await fetch(input, init);

  if (response.status === 401 || response.status === 403) {
    if (!options?.allowAuthError || (await isJwtExpiredBody(response))) {
      handleSessionExpired();
      throw new SessionExpiredError();
    }
  }

  return response;
};
