import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import {
  api,
  endServerSession,
  sessionStore,
  setSessionExpiredHandler,
  toSession,
  type AuthResponse,
} from "./api";
import { useI18n } from "./i18n";
import { TERMS_VERSION } from "./legal";

export interface RegisterInput {
  companyName: string;
  companyCity: string;
  companyEik: string;
  firstName: string;
  lastName: string;
  phone: string;
  email: string;
  password: string;
  marketingConsent: boolean;
}

/** A dealer account signed in here. Its session is never stored: the dealer dashboard is elsewhere. */
export class DealerAccountError extends Error {
  constructor() {
    super("Dealer account");
    this.name = "DealerAccountError";
  }
}

/** The body of POST /auth/register for a carrier. Exported for the test that pins it. */
export function buildRegisterPayload(input: RegisterInput) {
  return {
    accountType: "CARRIER",
    email: input.email.trim(),
    password: input.password,
    firstName: input.firstName.trim(),
    lastName: input.lastName.trim(),
    phone: input.phone.trim(),
    companyName: input.companyName.trim(),
    companyCity: input.companyCity.trim(),
    companyEik: input.companyEik.trim() || null,
    acceptedTermsVersion: TERMS_VERSION,
    marketingConsent: input.marketingConsent,
  };
}

// React StrictMode runs effects twice; a verification token works once, so both runs share one request.
const verifications = new Map<string, Promise<AuthResponse>>();

function verifyOnce(token: string): Promise<AuthResponse> {
  let request = verifications.get(token);
  if (!request) {
    request = api<AuthResponse>(`/auth/verify-email?token=${encodeURIComponent(token)}`, { auth: false });
    verifications.set(token, request);
    request.catch(() => verifications.delete(token));
  }
  return request;
}

interface AuthValue {
  /** The signed-in account; null when signed out. Stays the same while the session renews itself. */
  userId: string | null;
  login: (email: string, password: string) => Promise<void>;
  register: (input: RegisterInput) => Promise<void>;
  verifyEmail: (token: string) => Promise<void>;
  forgotPassword: (email: string) => Promise<void>;
  resetPassword: (token: string, newPassword: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const { t } = useI18n();
  const [userId, setUserId] = useState<string | null>(() => sessionStore.get()?.userId ?? null);

  // Data from one account must never render for the next: drop the cache when the account changes
  // away from a signed-in one (sign-out, expiry, another account in another tab). A renewed token
  // keeps the account, so the daily renewal keeps the cache.
  const previousUser = useRef(userId);
  useEffect(() => {
    if (previousUser.current && previousUser.current !== userId) queryClient.clear();
    previousUser.current = userId;
  }, [userId, queryClient]);

  useEffect(() => {
    setSessionExpiredHandler(() => {
      setUserId(null);
      toast(t.common.sessionExpired, { id: "session-expired" });
    });
    return () => setSessionExpiredHandler(null);
  }, [t]);

  // Signing in or out in another tab applies here too; its renewals change nothing here.
  useEffect(() => {
    const onStorage = (event: StorageEvent) => {
      if (event.key === sessionStore.key) setUserId(sessionStore.parse(event.newValue)?.userId ?? null);
    };
    window.addEventListener("storage", onStorage);
    return () => window.removeEventListener("storage", onStorage);
  }, []);

  const startSession = useCallback((auth: AuthResponse) => {
    if (auth.account_type !== "CARRIER") throw new DealerAccountError();
    sessionStore.set(toSession(auth));
    setUserId(auth.user_id);
  }, []);

  const login = useCallback(
    async (email: string, password: string) => {
      const auth = await api<AuthResponse>("/auth/login", {
        method: "POST",
        body: { email: email.trim(), password },
        auth: false,
      });
      startSession(auth);
    },
    [startSession],
  );

  const register = useCallback(async (input: RegisterInput) => {
    // 201 with a message only: the session starts when the email link is opened.
    await api<unknown>("/auth/register", { method: "POST", body: buildRegisterPayload(input), auth: false });
  }, []);

  const verifyEmail = useCallback(
    async (verificationToken: string) => {
      startSession(await verifyOnce(verificationToken));
    },
    [startSession],
  );

  const forgotPassword = useCallback(async (email: string) => {
    await api<unknown>("/auth/forgot-password", { method: "POST", body: { email: email.trim() }, auth: false });
  }, []);

  const resetPassword = useCallback(async (resetToken: string, newPassword: string) => {
    await api<unknown>("/auth/reset-password", {
      method: "POST",
      body: { token: resetToken, newPassword },
      auth: false,
    });
  }, []);

  const logout = useCallback(() => {
    const refreshToken = sessionStore.get()?.refreshToken;
    sessionStore.clear();
    setUserId(null);
    // Not awaited: signing out never waits on the network.
    if (refreshToken) void endServerSession(refreshToken);
  }, []);

  const value = useMemo(
    () => ({ userId, login, register, verifyEmail, forgotPassword, resetPassword, logout }),
    [userId, login, register, verifyEmail, forgotPassword, resetPassword, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthValue {
  const value = useContext(AuthContext);
  if (!value) throw new Error("useAuth must be used inside AuthProvider");
  return value;
}
