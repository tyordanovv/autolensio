import { useEffect } from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { beforeEach, afterEach, describe, expect, it, vi } from 'vitest';
import { toast } from 'sonner';

vi.mock('sonner', () => ({
  toast: { error: vi.fn(), success: vi.fn() },
}));

const TOKEN_KEY = 'car_analytics_token';
const USER_KEY = 'car_analytics_user';

// The session-expiry guard is module state, so each test gets a fresh module graph.
type AuthModule = typeof import('./AuthContext');
type ProtectedRouteModule = typeof import('@/components/ProtectedRoute');
let auth: AuthModule;
let ProtectedRoute: ProtectedRouteModule['default'];

const seedSession = () => {
  localStorage.setItem(TOKEN_KEY, 'expired.jwt.token');
  localStorage.setItem(USER_KEY, JSON.stringify({ user_id: '1', email: 'a@b.c', created_at: '' }));
};

const jsonResponse = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

const stubFetch = (response: Response) =>
  vi.stubGlobal('fetch', vi.fn().mockImplementation(() => Promise.resolve(response.clone())));

/** Stands in for a dashboard page: loads data through authFetch as soon as it mounts. */
const ProtectedPage = ({ onError }: { onError?: (error: unknown) => void }) => {
  useEffect(() => {
    auth.authFetch('https://api.test/dashboard/overview').catch(error => onError?.(error));
  }, [onError]);
  return <div>protected page</div>;
};

const renderApp = (onError?: (error: unknown) => void) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <auth.AuthProvider>
        <MemoryRouter initialEntries={['/']}>
          <Routes>
            <Route path="/login" element={<div>login page</div>} />
            <Route
              path="/"
              element={
                <ProtectedRoute>
                  <ProtectedPage onError={onError} />
                </ProtectedRoute>
              }
            />
          </Routes>
        </MemoryRouter>
      </auth.AuthProvider>
    </QueryClientProvider>,
  );

describe('expired session handling', () => {
  beforeEach(async () => {
    localStorage.clear();
    vi.mocked(toast.error).mockClear();
    vi.resetModules();
    auth = await import('./AuthContext');
    ProtectedRoute = (await import('@/components/ProtectedRoute')).default;
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('redirects to the login page and shows one popup when the token has expired', async () => {
    seedSession();
    stubFetch(jsonResponse(401, { error: 'JWT_EXPIRED' }));

    renderApp();

    await waitFor(() => expect(screen.getByText('login page')).toBeInTheDocument());
    expect(screen.queryByText('protected page')).not.toBeInTheDocument();
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
    expect(toast.error).toHaveBeenCalledTimes(1);
  });

  it('redirects on a bare 401 that carries no JWT_EXPIRED code', async () => {
    seedSession();
    stubFetch(new Response('', { status: 401 }));

    renderApp();

    await waitFor(() => expect(screen.getByText('login page')).toBeInTheDocument());
    expect(toast.error).toHaveBeenCalledTimes(1);
  });

  it('throws SessionExpiredError so callers can skip their own error toast', async () => {
    seedSession();
    stubFetch(jsonResponse(403, { error: 'FORBIDDEN' }));

    const onError = vi.fn();
    renderApp(onError);

    await waitFor(() => expect(onError).toHaveBeenCalled());
    expect(onError.mock.calls[0][0]).toBeInstanceOf(auth.SessionExpiredError);
    expect(auth.isSessionExpiredError(onError.mock.calls[0][0])).toBe(true);
  });

  it('shows a single popup when several requests fail at once', async () => {
    seedSession();
    stubFetch(jsonResponse(401, { error: 'JWT_EXPIRED' }));

    await Promise.allSettled([
      auth.authFetch('https://api.test/a'),
      auth.authFetch('https://api.test/b'),
      auth.authFetch('https://api.test/c'),
    ]);

    expect(toast.error).toHaveBeenCalledTimes(1);
  });

  it('hands a 401 back to the caller when allowAuthError is set (wrong current password)', async () => {
    seedSession();
    stubFetch(jsonResponse(401, { error: 'BAD_CREDENTIALS' }));

    const response = await auth.authFetch(
      'https://api.test/auth/change-password',
      {},
      { allowAuthError: true },
    );

    expect(response.status).toBe(401);
    expect(toast.error).not.toHaveBeenCalled();
    expect(localStorage.getItem(TOKEN_KEY)).not.toBeNull();
  });
});

describe('carrier accounts', () => {
  beforeEach(async () => {
    localStorage.clear();
    vi.resetModules();
    auth = await import('./AuthContext');
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  /** Signs in through the real provider and reports what login() threw, or null. */
  const LoginProbe = ({ onResult }: { onResult: (error: unknown) => void }) => {
    const { login } = auth.useAuth();
    useEffect(() => {
      login({ email: 'firma@example.com', password: 'secret123' }).then(() => onResult(null), onResult);
    }, [login, onResult]);
    return null;
  };

  const signInAs = async (accountType: 'DEALER' | 'CARRIER') => {
    stubFetch(jsonResponse(200, {
      access_token: `${accountType.toLowerCase()}.jwt.token`,
      expires_in: 86400,
      token_type: 'Bearer',
      user_id: '7',
      email: 'firma@example.com',
      account_type: accountType,
      created_at: '',
    }));
    const onResult = vi.fn();
    render(
      <QueryClientProvider client={new QueryClient()}>
        <auth.AuthProvider>
          <LoginProbe onResult={onResult} />
        </auth.AuthProvider>
      </QueryClientProvider>,
    );
    await waitFor(() => expect(onResult).toHaveBeenCalled());
    return onResult.mock.calls[0][0] as unknown;
  };

  it('turns a carrier away without keeping its token', async () => {
    const error = await signInAs('CARRIER');

    expect(error).toBeInstanceOf(auth.AuthApiError);
    expect((error as InstanceType<AuthModule['AuthApiError']>).code).toBe('CARRIER_ACCOUNT');
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
  });

  it('still signs a dealer in', async () => {
    const error = await signInAs('DEALER');

    expect(error).toBeNull();
    expect(localStorage.getItem(TOKEN_KEY)).toBe('dealer.jwt.token');
  });
});

describe('session renewal', () => {
  const REFRESH_KEY = 'car_analytics_refresh_token';
  const EXPIRES_KEY = 'car_analytics_token_expires_at';
  const DASHBOARD = 'https://api.test/dashboard/overview';

  beforeEach(async () => {
    localStorage.clear();
    vi.mocked(toast.error).mockClear();
    vi.resetModules();
    auth = await import('./AuthContext');
  });

  afterEach(() => {
    vi.unstubAllGlobals();
  });

  const seedRenewable = (expiresInMs: number) => {
    localStorage.setItem(TOKEN_KEY, 'old.jwt');
    localStorage.setItem(USER_KEY, JSON.stringify({ user_id: '1', email: 'a@b.c', created_at: '' }));
    localStorage.setItem(REFRESH_KEY, 'refresh-1');
    localStorage.setItem(EXPIRES_KEY, String(Date.now() + expiresInMs));
  };

  const renewed = (n: number) => jsonResponse(200, {
    access_token: `new-${n}.jwt`, expires_in: 86400, token_type: 'Bearer', user_id: '1', email: 'a@b.c',
    account_type: 'DEALER', created_at: '', refresh_token: `refresh-${n + 1}`,
  });

  /** Routes the stubbed fetch: /auth/refresh answers from `refresh`, anything else from `api`. */
  const route = (
    refresh: () => Promise<Response>,
    api: (authorization: string | null) => Promise<Response>,
  ) => {
    const fetchMock = vi.fn((input: RequestInfo | URL, init?: RequestInit) => {
      if (String(input).endsWith('/auth/refresh')) return refresh();
      return api(new Headers(init?.headers).get('Authorization'));
    });
    vi.stubGlobal('fetch', fetchMock);
    return fetchMock;
  };

  const call = () => auth.authFetch(DASHBOARD, { headers: auth.getAuthHeaders() });
  const refreshCalls = (fetchMock: ReturnType<typeof vi.fn>) =>
    fetchMock.mock.calls.filter(([input]) => String(input).endsWith('/auth/refresh'));

  it('renews a token about to run out before sending, and sends the new one', async () => {
    seedRenewable(30_000);
    const seen: (string | null)[] = [];
    const fetchMock = route(() => Promise.resolve(renewed(1)), authorization => {
      seen.push(authorization);
      return Promise.resolve(jsonResponse(200, {}));
    });

    const response = await call();

    expect(response.status).toBe(200);
    expect(seen).toEqual(['Bearer new-1.jwt']);
    expect(JSON.parse(refreshCalls(fetchMock)[0][1].body)).toEqual({ refreshToken: 'refresh-1' });
    expect(localStorage.getItem(TOKEN_KEY)).toBe('new-1.jwt');
    expect(localStorage.getItem(REFRESH_KEY)).toBe('refresh-2');
  });

  it('renews and sends once more when the API refuses the token as expired', async () => {
    seedRenewable(6 * 3600_000);
    const seen: (string | null)[] = [];
    route(() => Promise.resolve(renewed(1)), authorization => {
      seen.push(authorization);
      return Promise.resolve(authorization === 'Bearer old.jwt'
        ? jsonResponse(401, { error: 'JWT_EXPIRED' })
        : jsonResponse(200, {}));
    });

    const response = await call();

    expect(response.status).toBe(200);
    expect(seen).toEqual(['Bearer old.jwt', 'Bearer new-1.jwt']);
    expect(toast.error).not.toHaveBeenCalled();
  });

  it('shares one renewal between requests made together', async () => {
    seedRenewable(10_000);
    const fetchMock = route(() => Promise.resolve(renewed(1)), () => Promise.resolve(jsonResponse(200, {})));

    await Promise.all([call(), call(), call()]);

    expect(refreshCalls(fetchMock)).toHaveLength(1);
  });

  it('ends the session once when the API refuses the refresh token', async () => {
    seedRenewable(10_000);
    route(() => Promise.resolve(jsonResponse(401, { error: 'INVALID_REFRESH_TOKEN' })),
      () => Promise.resolve(jsonResponse(200, {})));

    const results = await Promise.allSettled([call(), call()]);

    results.forEach(result => {
      expect(result.status).toBe('rejected');
      expect(auth.isSessionExpiredError((result as PromiseRejectedResult).reason)).toBe(true);
    });
    expect(toast.error).toHaveBeenCalledTimes(1);
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull();
    expect(localStorage.getItem(REFRESH_KEY)).toBeNull();
  });

  it('keeps the session when the API cannot be asked, and uses the token it still has', async () => {
    seedRenewable(30_000);
    const seen: (string | null)[] = [];
    route(() => Promise.reject(new TypeError('Failed to fetch')), authorization => {
      seen.push(authorization);
      return Promise.resolve(jsonResponse(200, {}));
    });

    const response = await call();

    expect(response.status).toBe(200);
    expect(seen).toEqual(['Bearer old.jwt']);
    expect(localStorage.getItem(TOKEN_KEY)).toBe('old.jwt');
    expect(toast.error).not.toHaveBeenCalled();
  });

  it('ends a session stored before renewal existed the way it always did', async () => {
    seedSession();
    const fetchMock = route(() => Promise.resolve(renewed(1)),
      () => Promise.resolve(jsonResponse(401, { error: 'JWT_EXPIRED' })));

    await expect(call()).rejects.toBeInstanceOf(auth.SessionExpiredError);

    expect(refreshCalls(fetchMock)).toHaveLength(0);
    expect(toast.error).toHaveBeenCalledTimes(1);
  });

  it('keeps the refresh token from sign-in and hands it back to the API on sign-out', async () => {
    const fetchMock = vi.fn((input: RequestInfo | URL) => Promise.resolve(String(input).endsWith('/auth/login')
      ? jsonResponse(200, {
        access_token: 'dealer.jwt', expires_in: 86400, token_type: 'Bearer', user_id: '7',
        email: 'a@b.c', account_type: 'DEALER', created_at: '', refresh_token: 'refresh-login',
      })
      : new Response(null, { status: 204 })));
    vi.stubGlobal('fetch', fetchMock);
    const Probe = () => {
      const { login, logout } = auth.useAuth();
      useEffect(() => {
        login({ email: 'a@b.c', password: 'secret123' }).then(() => {
          expect(localStorage.getItem(REFRESH_KEY)).toBe('refresh-login');
          expect(Number(localStorage.getItem(EXPIRES_KEY))).toBeGreaterThan(Date.now());
          logout();
        });
      }, [login, logout]);
      return null;
    };
    render(
      <QueryClientProvider client={new QueryClient()}>
        <auth.AuthProvider>
          <Probe />
        </auth.AuthProvider>
      </QueryClientProvider>,
    );

    await waitFor(() => expect(fetchMock.mock.calls.some(([input]) => String(input).endsWith('/auth/logout'))).toBe(true));
    const logoutCall = fetchMock.mock.calls.find(([input]) => String(input).endsWith('/auth/logout'))!;
    const logoutInit = (logoutCall as unknown[])[1] as RequestInit;
    expect(JSON.parse(logoutInit.body as string)).toEqual({ refreshToken: 'refresh-login' });
    expect(localStorage.getItem(REFRESH_KEY)).toBeNull();
  });
});
