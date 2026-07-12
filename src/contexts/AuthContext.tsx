import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { AuthResponse, User, AuthenticateUserRequest, RegisterUserRequest, ErrorResponse } from '@/types/auth';
import { toast } from 'sonner';
import { API_ROOT } from '@/lib/config';

const API_LOGIN_URL = `${API_ROOT}/auth/login`;
const API_REGISTER_URL = `${API_ROOT}/auth/register`;
const API_VERIFY_EMAIL_URL = `${API_ROOT}/auth/verify-email`;

interface AuthContextType {
  user: User | null;
  token: string | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  login: (credentials: AuthenticateUserRequest) => Promise<void>;
  register: (credentials: RegisterUserRequest) => Promise<void>;
  verifyEmail: (token: string) => Promise<void>;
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

  const logout = useCallback(() => {
    clearStoredAuth();
    setToken(null);
    setUser(null);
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
    const { token, user } = persistAuth(authResponse);
    setToken(token);
    setUser(user);
  }, []);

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
    const { token, user } = persistAuth(authResponse);
    setToken(token);
    setUser(user);
  }, []);

  return (
    <AuthContext.Provider value={{ user, token, isAuthenticated: !!token, isLoading, login, register, verifyEmail, logout }}>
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

/**
 * Wrapper around fetch that auto-detects JWT_EXPIRED responses,
 * triggers logout, and shows a toast. Use this for all authenticated API calls.
 */
export const authFetch = async (input: RequestInfo | URL, init?: RequestInit): Promise<Response> => {
  const response = await fetch(input, init);

  if (response.status === 401 || response.status === 403) {
    try {
      const cloned = response.clone();
      const body = await cloned.json();
      if (body?.error === 'JWT_EXPIRED') {
        clearStoredAuth();
        globalLogout?.();
        toast.error('Session expired', {
          description: 'Your session has expired. Please log in again.',
          position: 'bottom-center',
        });
        throw new Error('Session expired');
      }
    } catch (e) {
      if ((e as Error).message === 'Session expired') throw e;
      // couldn't parse – not a JWT error, let caller handle
    }
  }

  return response;
};
