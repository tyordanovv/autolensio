import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { QueryClient } from "@tanstack/react-query";
import { sessionStore } from "@/lib/api";
import { setFreeSpots, SPOTS_DEBOUNCE_MS, tripsKey, type Trip } from "@/lib/trips";

const base: Trip = {
  id: 1,
  carrierCompanyName: null,
  carrierCity: null,
  carrierVerified: false,
  stops: [],
  departureDate: "2026-12-12",
  freeSpots: 3,
  capacity: 8,
  active: true,
  pricePerCar: null,
  contactRevealCount: 0,
  createdAt: "",
  updatedAt: "",
};

let nextId = 100;

/** A fresh trip id per test: the sync queue is module state, keyed by trip. */
function setup() {
  const trip = { ...base, id: nextId++ };
  const queryClient = new QueryClient();
  queryClient.setQueryData<Trip[]>(tripsKey, [trip]);
  const current = () => queryClient.getQueryData<Trip[]>(tripsKey)![0];
  return { queryClient, current, spots: () => current().freeSpots };
}

/** Each PATCH waits until the test answers it, so overlapping requests would show. */
function controllableFetch() {
  const sent: number[] = [];
  const answer: Array<(ok: boolean) => void> = [];
  globalThis.fetch = vi.fn(async (_url: RequestInfo | URL, init?: RequestInit) => {
    const value = JSON.parse(String(init?.body)).freeSpots as number;
    sent.push(value);
    const ok = await new Promise<boolean>((resolve) => answer.push(resolve));
    return ok
      ? new Response(JSON.stringify({ ...base, freeSpots: value }), { status: 200 })
      : new Response(JSON.stringify({ error: "INTERNAL_ERROR" }), { status: 500 });
  }) as typeof fetch;
  return { sent, answer };
}

describe("free spots", () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ["setTimeout", "clearTimeout"] });
    sessionStore.set({ accessToken: "token", expiresAt: Date.now() + 3_600_000, refreshToken: "refresh", userId: "u1" });
  });
  afterEach(() => {
    vi.useRealTimers();
  });

  it("shows each tap at once and sends one request for a quick run of taps", async () => {
    const { queryClient, current, spots } = setup();
    const { sent, answer } = controllableFetch();
    const onError = vi.fn();

    setFreeSpots(queryClient, current(), 4, onError);
    setFreeSpots(queryClient, current(), 5, onError);
    setFreeSpots(queryClient, current(), 6, onError);
    expect(spots()).toBe(6);

    await vi.advanceTimersByTimeAsync(SPOTS_DEBOUNCE_MS - 1);
    expect(sent).toEqual([]);
    await vi.advanceTimersByTimeAsync(1);
    await vi.waitFor(() => expect(sent).toEqual([6]));

    answer[0](true);
    await vi.waitFor(() => expect(spots()).toBe(6));
    expect(onError).not.toHaveBeenCalled();
  });

  it("never overlaps requests for one trip, and the newest value wins", async () => {
    const { queryClient, current, spots } = setup();
    const { sent, answer } = controllableFetch();
    const onError = vi.fn();

    setFreeSpots(queryClient, current(), 2, onError);
    await vi.advanceTimersByTimeAsync(SPOTS_DEBOUNCE_MS);
    await vi.waitFor(() => expect(sent).toEqual([2]));

    // A tap while that request is out waits for it rather than racing it.
    setFreeSpots(queryClient, current(), 1, onError);
    await vi.advanceTimersByTimeAsync(SPOTS_DEBOUNCE_MS);
    expect(sent).toEqual([2]);
    expect(spots()).toBe(1);

    answer[0](true);
    await vi.waitFor(() => expect(sent).toEqual([2, 1]));
    // The older answer did not put 2 back over the newer 1.
    expect(spots()).toBe(1);

    answer[1](true);
    await vi.waitFor(() => expect(answer).toHaveLength(2));
    expect(spots()).toBe(1);
    expect(onError).not.toHaveBeenCalled();
  });

  it("goes back to the saved number and reports once when saving fails", async () => {
    const { queryClient, current, spots } = setup();
    const { answer } = controllableFetch();
    const onError = vi.fn();

    setFreeSpots(queryClient, current(), 0, onError);
    expect(spots()).toBe(0);
    await vi.advanceTimersByTimeAsync(SPOTS_DEBOUNCE_MS);
    await vi.waitFor(() => expect(answer).toHaveLength(1));

    answer[0](false);
    await vi.waitFor(() => expect(onError).toHaveBeenCalledTimes(1));
    expect(spots()).toBe(3);
  });
});
