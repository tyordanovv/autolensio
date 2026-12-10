import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import Login from './Login';
import { TERMS_VERSION } from '@/lib/legal';
import i18n from '@/i18n';

const login = vi.fn();
const register = vi.fn();
const googleSignIn = vi.fn();
const googleRegister = vi.fn();

const toastSuccess = vi.fn();
vi.mock('sonner', () => ({ toast: { success: (...args: unknown[]) => toastSuccess(...args), error: vi.fn() } }));

vi.mock('@/lib/config', () => ({ API_ROOT: 'http://api.test', GOOGLE_CLIENT_ID: 'test-client.apps.googleusercontent.com' }));

// Google's real button is an iframe from accounts.google.com; stand in for "the user picked an account".
vi.mock('@/components/auth/GoogleSignInButton', () => ({
  default: ({ onCredential }: { onCredential: (credential: string) => void }) => (
    <button type="button" onClick={() => onCredential('google-id-token')}>Google</button>
  ),
}));

vi.mock('@/contexts/AuthContext', async importOriginal => {
  const actual = await importOriginal<typeof import('@/contexts/AuthContext')>();
  return {
    ...actual,
    useAuth: () => ({ login, register, googleSignIn, googleRegister, isAuthenticated: false }),
  };
});

const renderAt = (path: string) =>
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Login initialRegister />} />
        <Route path="/" element={<div>dashboard</div>} />
        <Route path="/garage" element={<div>garage</div>} />
      </Routes>
    </MemoryRouter>,
  );

const type = (label: RegExp, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });

describe('Continue with Google', () => {
  beforeEach(async () => {
    [login, register, googleSignIn, googleRegister, toastSuccess].forEach((fn) => fn.mockReset());
    await i18n.changeLanguage('en');
  });

  it('signs an already linked account straight in, without a notice', async () => {
    googleSignIn.mockResolvedValue({ status: 'AUTHENTICATED', nextPath: null, link: 'ALREADY_LINKED' });
    renderAt('/login');

    fireEvent.click(screen.getByRole('button', { name: 'Google' }));

    expect(await screen.findByText('dashboard')).toBeInTheDocument();
    expect(googleSignIn).toHaveBeenCalledWith('google-id-token');
    expect(toastSuccess).not.toHaveBeenCalled();
  });

  it('tells an existing password account that Google is now connected', async () => {
    googleSignIn.mockResolvedValue({ status: 'AUTHENTICATED', nextPath: null, link: 'LINKED' });
    renderAt('/login');

    fireEvent.click(screen.getByRole('button', { name: 'Google' }));

    expect(await screen.findByText('dashboard')).toBeInTheDocument();
    expect(toastSuccess).toHaveBeenCalledWith(expect.stringMatching(/google account is now connected/i));
  });

  it('explains the removed password when Google verified a pending account', async () => {
    googleSignIn.mockResolvedValue({ status: 'AUTHENTICATED', nextPath: '/garage', link: 'LINKED_AND_VERIFIED' });
    renderAt('/login');

    fireEvent.click(screen.getByRole('button', { name: 'Google' }));

    expect(await screen.findByText('garage')).toBeInTheDocument();
    expect(toastSuccess).toHaveBeenCalledWith(
      expect.stringMatching(/confirmed through google/i),
      expect.objectContaining({ description: expect.stringMatching(/password set at registration was removed/i) }),
    );
  });

  it('says a wrong password in the user\'s language, not the server\'s', async () => {
    const { AuthApiError } = await import('@/contexts/AuthContext');
    login.mockRejectedValue(new AuthApiError('Invalid email or password', 'AUTHENTICATION_ERROR'));
    await i18n.changeLanguage('bg');
    renderAt('/login');

    type(/имейл/i, 'ivan@gmail.com');
    type(/^парола$/i, 'wrong-password');
    fireEvent.click(screen.getByRole('button', { name: /^вход$/i }));

    expect(await screen.findByText('Грешен имейл или парола.')).toBeInTheDocument();
  });

  it('points a password registration for a Google account to the Google button, on step 1', async () => {
    const { AuthApiError } = await import('@/contexts/AuthContext');
    register.mockRejectedValue(new AuthApiError('exists', 'EMAIL_REGISTERED_WITH_GOOGLE'));
    renderAt('/register');

    type(/first name/i, 'Ivan');
    type(/last name/i, 'Petrov');
    type(/email/i, 'ivan@gmail.com');
    type(/phone/i, '+359881234567');
    type(/^password$/i, 'hunter2hunter2');
    type(/confirm password/i, 'hunter2hunter2');
    fireEvent.click(screen.getByRole('button', { name: /continue/i }));
    fireEvent.click(await screen.findByRole('checkbox', { name: /terms and conditions/i }));
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    expect(await screen.findByText(/already registered with google/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/email/i)).toHaveValue('ivan@gmail.com');
  });

  it('localizes "email already registered" for a password registration', async () => {
    const { AuthApiError } = await import('@/contexts/AuthContext');
    register.mockRejectedValue(new AuthApiError('Email already registered: ivan@gmail.com', 'EMAIL_ALREADY_EXISTS'));
    renderAt('/register');

    type(/first name/i, 'Ivan');
    type(/last name/i, 'Petrov');
    type(/email/i, 'ivan@gmail.com');
    type(/phone/i, '+359881234567');
    type(/^password$/i, 'hunter2hunter2');
    type(/confirm password/i, 'hunter2hunter2');
    fireEvent.click(screen.getByRole('button', { name: /continue/i }));
    fireEvent.click(await screen.findByRole('checkbox', { name: /terms and conditions/i }));
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    expect(await screen.findByText(/an account with this email already exists/i)).toBeInTheDocument();
    expect(screen.queryByText(/email already registered:/i)).not.toBeInTheDocument();
  });

  it('explains a Google account whose email Google has not verified', async () => {
    const { AuthApiError } = await import('@/contexts/AuthContext');
    googleSignIn.mockRejectedValue(new AuthApiError('not verified', 'GOOGLE_EMAIL_NOT_VERIFIED'));
    renderAt('/login');

    fireEvent.click(screen.getByRole('button', { name: 'Google' }));

    expect(await screen.findByText(/google has not verified the email/i)).toBeInTheDocument();
  });

  it('completes a new account without a password and lands where onboarding continues', async () => {
    googleSignIn.mockResolvedValue({
      status: 'REGISTRATION_REQUIRED',
      signupToken: 'signup-token',
      email: 'ivan@gmail.com',
      firstName: 'Ivan',
      lastName: 'Petrov-Vasilev-Dimitrov-Stoyanov',
    });
    googleRegister.mockResolvedValue('/garage?import=1');
    renderAt('/login');

    fireEvent.click(screen.getByRole('button', { name: 'Google' }));

    expect(await screen.findByText(/google account ivan@gmail.com is connected/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/email/i)).toHaveValue('ivan@gmail.com');
    expect(screen.getByLabelText(/email/i)).toHaveAttribute('readonly');
    expect(screen.getByLabelText(/first name/i)).toHaveValue('Ivan');
    expect((screen.getByLabelText(/last name/i) as HTMLInputElement).value).toHaveLength(20);
    expect(screen.queryByLabelText(/^password$/i)).not.toBeInTheDocument();
    expect(screen.queryByLabelText(/confirm password/i)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Google' })).not.toBeInTheDocument();

    type(/last name/i, 'Petrov');
    type(/phone/i, '+359881234567');
    fireEvent.click(screen.getByRole('button', { name: /continue/i }));
    fireEvent.click(await screen.findByRole('checkbox', { name: /terms and conditions/i }));
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    expect(await screen.findByText('garage')).toBeInTheDocument();
    expect(googleRegister).toHaveBeenCalledWith({
      signupToken: 'signup-token',
      firstName: 'Ivan',
      lastName: 'Petrov',
      phone: '+359881234567',
      officialDealer: false,
      dealershipName: null,
      dealershipCity: null,
      acceptedTermsVersion: TERMS_VERSION,
      marketingConsent: true,
      storefrontUrl: null,
    });
    expect(register).not.toHaveBeenCalled();
  });

  it('sends the dealer back to Google when the signup token has expired', async () => {
    const { AuthApiError } = await import('@/contexts/AuthContext');
    googleSignIn.mockResolvedValue({
      status: 'REGISTRATION_REQUIRED', signupToken: 'old', email: 'ivan@gmail.com', firstName: 'Ivan', lastName: 'Petrov',
    });
    googleRegister.mockRejectedValue(new AuthApiError('expired', 'GOOGLE_SIGNUP_EXPIRED'));
    renderAt('/register');

    fireEvent.click(screen.getByRole('button', { name: 'Google' }));
    await screen.findByText(/google account ivan@gmail.com is connected/i);
    type(/phone/i, '+359881234567');
    fireEvent.click(screen.getByRole('button', { name: /continue/i }));
    fireEvent.click(await screen.findByRole('checkbox', { name: /terms and conditions/i }));
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    expect(await screen.findByText(/your google session expired/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Google' })).toBeInTheDocument();
  });

  it('tells a Google-only account to use Google when it tries a password', async () => {
    const { AuthApiError } = await import('@/contexts/AuthContext');
    login.mockRejectedValue(new AuthApiError('This account signs in with Google', 'GOOGLE_SIGN_IN_REQUIRED'));
    renderAt('/login');

    type(/email/i, 'ivan@gmail.com');
    type(/^password$/i, 'whatever1');
    fireEvent.click(screen.getByRole('button', { name: /^sign in$/i }));

    await waitFor(() =>
      expect(screen.getByText(/signs in with google and has no password/i)).toBeInTheDocument(),
    );
  });
});
