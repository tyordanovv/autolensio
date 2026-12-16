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
