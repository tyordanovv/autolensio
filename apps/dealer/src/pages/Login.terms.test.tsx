import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import Login from './Login';
import { TERMS_VERSION } from '@/lib/legal';
import i18n from '@/i18n';

const register = vi.fn();

vi.mock('@/contexts/AuthContext', async importOriginal => {
  const actual = await importOriginal<typeof import('@/contexts/AuthContext')>();
  return {
    ...actual,
    useAuth: () => ({
      login: vi.fn(),
      register,
      isAuthenticated: false,
    }),
  };
});

const renderRegister = () =>
  render(
    <MemoryRouter initialEntries={['/register']}>
      <Routes>
        <Route path="/register" element={<Login initialRegister />} />
        <Route path="/terms" element={<div>terms page</div>} />
      </Routes>
    </MemoryRouter>,
  );

const type = (label: RegExp, value: string) =>
  fireEvent.change(screen.getByLabelText(label), { target: { value } });

/** Fill step 1 (personal details) and continue to step 2, where the terms checkbox lives. */
const completeStepOne = () => {
  type(/first name/i, 'Ivan');
  type(/last name/i, 'Petrov');
  type(/email/i, 'ivan@example.com');
  type(/phone/i, '+359881234567');
  type(/^password$/i, 'hunter2hunter2');
  type(/confirm password/i, 'hunter2hunter2');
  fireEvent.click(screen.getByRole('button', { name: /continue/i }));
};

describe('registration terms acceptance', () => {
  beforeEach(async () => {
    register.mockReset();
    // The app defaults to Bulgarian; assert against the English strings for readability.
    await i18n.changeLanguage('en');
  });

  it('blocks account creation until the terms checkbox is ticked', async () => {
    renderRegister();
    completeStepOne();

    fireEvent.click(await screen.findByRole('button', { name: /create account/i }));

    await waitFor(() =>
      expect(screen.getByText(/please accept the terms and conditions/i)).toBeInTheDocument(),
    );
    expect(register).not.toHaveBeenCalled();
  });

  it('sends the accepted terms version once the user ticks the box', async () => {
    renderRegister();
    completeStepOne();

    fireEvent.click(await screen.findByRole('checkbox', { name: /terms and conditions/i }));
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));

    await waitFor(() => expect(register).toHaveBeenCalledTimes(1));
    expect(register.mock.calls[0][0]).toMatchObject({
      email: 'ivan@example.com',
      acceptedTermsVersion: TERMS_VERSION,
    });
  });

  it('links the terms document from the checkbox label', async () => {
    renderRegister();
    completeStepOne();

    const link = await screen.findByRole('link', { name: /terms and conditions/i });
    expect(link).toHaveAttribute('href', '/terms');
  });
});
