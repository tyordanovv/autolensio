import { describe, expect, it } from "vitest";
import { fireEvent, screen, waitFor } from "@testing-library/react";
import { sessionStore } from "@/lib/api";
import { buildRegisterPayload, useAuth } from "@/lib/auth";
import { TERMS_VERSION } from "@/lib/legal";
import { mockFetch, renderApp, renderAt } from "./render";

const authResponse = (accountType: "DEALER" | "CARRIER") => ({
  access_token: `token-${accountType}`,
  expires_in: 86400,
  token_type: "Bearer",
  user_id: "u1",
  email: "ivan@example.com",
  account_type: accountType,
  created_at: "2026-12-10T08:00:00Z",
  refresh_token: `refresh-${accountType}`,
});

const me = {
  userId: "u1",
  email: "ivan@example.com",
  firstName: "Иван",
  lastName: "Петров",
  phone: "+359888123456",
  accountType: "CARRIER",
  companyName: "Транс Ауто",
  companyCity: "Пловдив",
  companyEik: null,
  carrierVerified: false,
  hasPassword: true,
  googleLinked: false,
  marketingConsent: true,
};

function signIn() {
  fireEvent.change(screen.getByLabelText("Имейл"), { target: { value: "ivan@example.com" } });
  fireEvent.change(screen.getByLabelText("Парола"), { target: { value: "secret-123" } });
  fireEvent.click(screen.getByRole("button", { name: "Влез" }));
}

describe("sign-in", () => {
  it("turns a dealer account away to the dealer dashboard and keeps no session", async () => {
    mockFetch((url) => (url.endsWith("/auth/login") ? { status: 200, body: authResponse("DEALER") } : undefined));
    renderApp("/login");
    signIn();

    expect(await screen.findByText(/профил на автокъща/)).toBeInTheDocument();
    const link = screen.getByRole("link", { name: /Към таблото за автокъщи/ });
    expect(link.getAttribute("href")).toMatch(/\/login$/);
    expect(sessionStore.get()).toBeNull();
  });

  it("signs a carrier in and opens their trips", async () => {
    mockFetch((url) => {
      if (url.endsWith("/auth/login")) return { status: 200, body: authResponse("CARRIER") };
      if (url.endsWith("/users/me")) return { status: 200, body: me };
      if (url.endsWith("/carrier/trips")) return { status: 200, body: [] };
      if (url.endsWith("/carrier/loads")) return { status: 200, body: [] };
      return undefined;
    });
    renderApp("/login");
    signIn();

    expect(await screen.findByRole("heading", { name: "Моите курсове" })).toBeInTheDocument();
    expect(sessionStore.get()).toMatchObject({
      accessToken: "token-CARRIER",
      refreshToken: "refresh-CARRIER",
      userId: "u1",
    });
    expect(await screen.findByText("Публикувай първия си курс")).toBeInTheDocument();
    // Loads from dealers are live: a real destination, no "Скоро" left anywhere.
    expect(screen.getAllByRole("link", { name: "Заявки" }).length).toBeGreaterThan(0);
    expect(screen.queryByText("Скоро")).toBeNull();
  });

  it("explains an unconfirmed email instead of a generic failure", async () => {
    mockFetch(() => ({ status: 403, body: { error: "EMAIL_NOT_VERIFIED", message: "Email not verified" } }));
    renderApp("/login");
    signIn();
    expect(await screen.findByText(/още не е потвърден/)).toBeInTheDocument();
  });

  it("sends a signed-out visitor from a private page to sign-in", async () => {
    renderApp("/trips");
    expect(await screen.findByRole("heading", { name: "Вход" })).toBeInTheDocument();
  });
});

const HOUR = 3_600_000;

function SignOut() {
  const { logout } = useAuth();
  return <button onClick={logout}>Изход</button>;
}

describe("session", () => {
  it("renews a day-old session without a sign-in screen", async () => {
    sessionStore.set({ accessToken: "yesterday", expiresAt: Date.now() - HOUR, refreshToken: "r1", userId: "u1" });
    const calls = mockFetch((url, init) => {
      if (url.endsWith("/auth/refresh")) return { status: 200, body: authResponse("CARRIER") };
      if (new Headers(init.headers).get("Authorization") !== "Bearer token-CARRIER") return undefined;
      if (url.endsWith("/users/me")) return { status: 200, body: me };
      if (url.endsWith("/carrier/trips")) return { status: 200, body: [] };
      return undefined;
    });
    renderApp("/trips");

    expect(await screen.findByRole("heading", { name: "Моите курсове" })).toBeInTheDocument();
    expect(calls.filter((call) => call.url.endsWith("/auth/refresh"))).toHaveLength(1);
    expect(sessionStore.get()).toMatchObject({ accessToken: "token-CARRIER", refreshToken: "refresh-CARRIER" });
  });

  it("returns to sign-in, once, when the session can no longer be renewed", async () => {
    sessionStore.set({ accessToken: "old-token", expiresAt: Date.now() + HOUR, refreshToken: "r1", userId: "u1" });
    mockFetch((url) =>
      url.endsWith("/auth/refresh")
        ? { status: 401, body: { error: "INVALID_REFRESH_TOKEN", message: "The session has ended, sign in again" } }
        : { status: 401, body: { error: "JWT_EXPIRED", message: "Token has expired" } },
    );
    renderApp("/trips");

    expect(await screen.findByRole("heading", { name: "Вход" })).toBeInTheDocument();
    expect(await screen.findByText("Сесията ти изтече. Влез отново.")).toBeInTheDocument();
    expect(sessionStore.get()).toBeNull();
  });

  it("ends the session on the server as well when signing out", async () => {
    sessionStore.set({ accessToken: "a", expiresAt: Date.now() + HOUR, refreshToken: "r1", userId: "u1" });
    const calls = mockFetch((url) => (url.endsWith("/auth/logout") ? { status: 204 } : undefined));
    renderAt(<SignOut />);

    fireEvent.click(screen.getByRole("button", { name: "Изход" }));

    expect(sessionStore.get()).toBeNull();
    await waitFor(() => expect(calls).toHaveLength(1));
    expect(calls[0].init.method).toBe("POST");
    expect(JSON.parse(String(calls[0].init.body))).toEqual({ refreshToken: "r1" });
    expect(new Headers(calls[0].init.headers).get("Authorization")).toBeNull();
  });
});

describe("registration", () => {
  it("registers a carrier against the current terms", () => {
    const payload = buildRegisterPayload({
      companyName: " Транс Ауто ЕООД ",
      companyCity: "Пловдив",
      companyEik: "  ",
      firstName: "Иван",
      lastName: "Петров",
      phone: " +359 888 123 456 ",
      email: " ivan@example.com ",
      password: "secret-123",
      marketingConsent: true,
    });
    expect(payload).toEqual({
      accountType: "CARRIER",
      email: "ivan@example.com",
      password: "secret-123",
      firstName: "Иван",
      lastName: "Петров",
      phone: "+359 888 123 456",
      companyName: "Транс Ауто ЕООД",
      companyCity: "Пловдив",
      companyEik: null,
      acceptedTermsVersion: TERMS_VERSION,
      marketingConsent: true,
    });
  });

  it("will not submit without the terms, and says why", async () => {
    const calls = mockFetch(() => undefined);
    renderApp("/register");
    fireEvent.click(screen.getByRole("button", { name: "Създай профил" }));
    expect(await screen.findByText("За да продължиш, приеми условията.")).toBeInTheDocument();
    expect(calls).toHaveLength(0);
  });
});
