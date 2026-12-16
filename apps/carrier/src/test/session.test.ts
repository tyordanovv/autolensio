import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api, sessionStore, SessionExpiredError, setSessionExpiredHandler, type Session } from "@/lib/api";
import { mockFetch } from "./render";

const HOUR = 3_600_000;

function session(overrides: Partial<Session> = {}): Session {
  return { accessToken: "access-1", expiresAt: Date.now() + HOUR, refreshToken: "refresh-1", userId: "u1", ...overrides };
}

/** POST /auth/refresh's answer: the next pair. */
const renewed = {
  access_token: "access-2",
  expires_in: 86400,
  token_type: "Bearer",
  user_id: "u1",
  email: "ivan@example.com",
  account_type: "CARRIER",
  created_at: "2026-12-10T08:00:00Z",
  refresh_token: "refresh-2",
};

const bearer = (init: RequestInit) => new Headers(init.headers).get("Authorization");
const isRefresh = (url: string) => url.endsWith("/auth/refresh");

describe("session renewal", () => {
  const sessionEnded = vi.fn();
  beforeEach(() => setSessionExpiredHandler(sessionEnded));
  afterEach(() => {
    setSessionExpiredHandler(null);
    sessionEnded.mockReset();
  });

  it("renews a token about to run out before the request leaves", async () => {
    sessionStore.set(session({ expiresAt: Date.now() + 30_000 }));
    const calls = mockFetch((url, init) => {
      if (isRefresh(url)) return { status: 200, body: renewed };
      return bearer(init) === "Bearer access-2" ? { status: 200, body: [] } : undefined;
    });

    await expect(api("/carrier/trips")).resolves.toEqual([]);

    expect(calls.map((call) => isRefresh(call.url))).toEqual([true, false]);
    expect(JSON.parse(String(calls[0].init.body))).toEqual({ refreshToken: "refresh-1" });
    expect(bearer(calls[0].init)).toBeNull();
    expect(sessionStore.get()).toMatchObject({ accessToken: "access-2", refreshToken: "refresh-2", userId: "u1" });
  });

  it("renews once and sends again when the API refuses a token this device thought fresh", async () => {
    sessionStore.set(session());
    const calls = mockFetch((url, init) => {
      if (isRefresh(url)) return { status: 200, body: renewed };
      if (bearer(init) === "Bearer access-1") return { status: 401, body: { error: "JWT_EXPIRED", message: "Token has expired" } };
      return { status: 200, body: { saved: true } };
    });

    await expect(api("/carrier/trips/1", { method: "PATCH", body: { freeSpots: 2 } })).resolves.toEqual({ saved: true });

    expect(calls).toHaveLength(3);
    expect(JSON.parse(String(calls[2].init.body))).toEqual({ freeSpots: 2 });
    expect(sessionEnded).not.toHaveBeenCalled();
  });

  it("shares one renewal between requests that need it at the same time", async () => {
    sessionStore.set(session({ expiresAt: Date.now() - 1 }));
    const calls = mockFetch((url) => (isRefresh(url) ? { status: 200, body: renewed } : { status: 200, body: [] }));

    await Promise.all([api("/carrier/trips"), api("/users/me"), api("/carrier/trips/1")]);

    expect(calls.filter((call) => isRefresh(call.url))).toHaveLength(1);
    expect(calls.filter((call) => bearer(call.init) === "Bearer access-2")).toHaveLength(3);
  });

  it("ends the session once when the refresh token is refused", async () => {
    sessionStore.set(session({ expiresAt: Date.now() - 1 }));
    mockFetch(() => ({ status: 401, body: { error: "INVALID_REFRESH_TOKEN", message: "The session has ended" } }));

    const results = await Promise.allSettled([api("/carrier/trips"), api("/users/me")]);

    for (const result of results) {
      expect(result.status).toBe("rejected");
      expect((result as PromiseRejectedResult).reason).toBeInstanceOf(SessionExpiredError);
    }
    expect(sessionStore.get()).toBeNull();
    expect(sessionEnded).toHaveBeenCalledTimes(1);
  });

  it("keeps the session when the renewal cannot reach the API", async () => {
    const stored = session({ expiresAt: Date.now() - 1 });
    sessionStore.set(stored);
    globalThis.fetch = vi.fn(async () => {
      throw new TypeError("Failed to fetch");
    }) as typeof fetch;

    await expect(api("/carrier/trips")).rejects.toMatchObject({ code: "NETWORK" });

    expect(sessionStore.get()).toEqual(stored);
    expect(sessionEnded).not.toHaveBeenCalled();
  });

  it("keeps the session through a server error, and tries again on the next request", async () => {
    sessionStore.set(session({ expiresAt: Date.now() - 1 }));
    const refreshAnswers = [{ status: 503, body: { error: "SERVICE_UNAVAILABLE", message: "" } }, { status: 200, body: renewed }];
    mockFetch((url) => (isRefresh(url) ? refreshAnswers.shift() : { status: 200, body: [] }));

    await expect(api("/carrier/trips")).rejects.toMatchObject({ status: 503 });
    expect(sessionStore.get()?.refreshToken).toBe("refresh-1");

    await expect(api("/carrier/trips")).resolves.toEqual([]);
    expect(sessionStore.get()?.refreshToken).toBe("refresh-2");
  });

  it("uses the session another tab renewed while this one waited for the lock", async () => {
    sessionStore.set(session({ expiresAt: Date.now() - 1 }));
    // The other tab holds the lock: by the time this tab gets it, the renewed session is stored.
    Object.defineProperty(navigator, "locks", {
      configurable: true,
      value: {
        request: async (_name: string, task: () => Promise<unknown>) => {
          sessionStore.set(session({ accessToken: "access-other-tab", refreshToken: "refresh-other-tab" }));
          return task();
        },
      },
    });
    try {
      const calls = mockFetch((_url, init) => (bearer(init) === "Bearer access-other-tab" ? { status: 200, body: [] } : undefined));

      await expect(api("/carrier/trips")).resolves.toEqual([]);

      expect(calls).toHaveLength(1);
      expect(sessionStore.get()?.refreshToken).toBe("refresh-other-tab");
    } finally {
      delete (navigator as { locks?: unknown }).locks;
    }
  });

  it("does not bring back a session signed out while its renewal was on its way", async () => {
    sessionStore.set(session({ expiresAt: Date.now() - 1 }));
    let answerRefresh: (() => void) | undefined;
    globalThis.fetch = vi.fn(async (input: RequestInfo | URL) => {
      if (!isRefresh(String(input))) throw new Error(`Unexpected request: ${String(input)}`);
      await new Promise<void>((resolve) => (answerRefresh = resolve));
      return new Response(JSON.stringify(renewed), { status: 200 });
    }) as typeof fetch;

    const request = api("/carrier/trips");
    await vi.waitFor(() => expect(answerRefresh).toBeDefined());
    sessionStore.clear();
    answerRefresh?.();

    await expect(request).rejects.toBeInstanceOf(SessionExpiredError);
    expect(sessionStore.get()).toBeNull();
    expect(sessionEnded).not.toHaveBeenCalled();
  });

  it("leaves a newer sign-in alone when an old session's request fails", async () => {
    sessionStore.set(session());
    let answer: (() => void) | undefined;
    globalThis.fetch = vi.fn(async () => {
      await new Promise<void>((resolve) => (answer = resolve));
      return new Response(null, { status: 403 });
    }) as typeof fetch;

    const request = api("/carrier/trips");
    await vi.waitFor(() => expect(answer).toBeDefined());
    // Another account signs in, in another tab, while the old request is out.
    sessionStore.set(session({ accessToken: "access-other-user", refreshToken: "refresh-other-user", userId: "u2" }));
    answer?.();

    await expect(request).rejects.toBeInstanceOf(SessionExpiredError);
    expect(sessionStore.get()?.userId).toBe("u2");
    expect(sessionEnded).not.toHaveBeenCalled();
  });
});
