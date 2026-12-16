import type { ReactElement } from "react";
import { render } from "@testing-library/react";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { AppRoutes } from "@/App";
import { createQueryClient, Providers } from "@/providers";

/** Renders the real routes at `path`, inside the same providers the app uses. */
export function renderApp(path: string) {
  const queryClient = createQueryClient();
  return render(
    <Providers queryClient={queryClient} language="bg">
      <MemoryRouter initialEntries={[path]}>
        <AppRoutes />
      </MemoryRouter>
    </Providers>,
  );
}

/** Renders one element at a route, for component-level tests. */
export function renderAt(element: ReactElement, path = "/") {
  return render(
    <Providers queryClient={createQueryClient()} language="bg">
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="*" element={element} />
        </Routes>
      </MemoryRouter>
    </Providers>,
  );
}

type Handler = (url: string, init: RequestInit) => { status: number; body?: unknown } | undefined;

/** A fetch stand-in answering by URL and method; anything unhandled fails the test loudly. */
export function mockFetch(handler: Handler) {
  const calls: { url: string; init: RequestInit }[] = [];
  const fetchMock = async (input: RequestInfo | URL, init: RequestInit = {}) => {
    const url = String(input);
    calls.push({ url, init });
    const answer = handler(url, init);
    if (!answer) throw new Error(`Unexpected request: ${init.method ?? "GET"} ${url}`);
    return new Response(answer.body === undefined ? null : JSON.stringify(answer.body), {
      status: answer.status,
      headers: { "Content-Type": "application/json" },
    });
  };
  globalThis.fetch = fetchMock as typeof fetch;
  return calls;
}
