import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { OnboardingProvider, useAutoStartTour } from './OnboardingContext';
import i18n from '@/i18n';

const TOKEN_KEY = 'car_analytics_token';
const USER_KEY = 'car_analytics_user';

const buildProfile = (completedOnboardingTours: string[] = []) => ({
  userId: 'u-1',
  email: 'demo@dealer.bg',
  firstName: 'Demo',
  lastName: 'Dealer',
  createdAt: '2025-01-01T00:00:00Z',
  planType: 'PREMIUM',
  modelLimitPerMonth: 100,
  queryLimitPerMonth: -1,
  completedOnboardingTours,
});

const jsonResponse = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

// Stand-ins for the three data-tour targets the dashboard tour steps through —
// TourStep only renders a step once its target actually exists in the DOM.
const DashboardPageStub = () => {
  useAutoStartTour('dashboard', true);
  return (
    <>
      <div data-tour="dashboard-search">search area</div>
      <div data-tour="dashboard-stats">stats area</div>
      <div data-tour="dashboard-sold-table">sold table area</div>
    </>
  );
};

const renderWithProviders = () => {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={['/']}>
        <OnboardingProvider>
          <DashboardPageStub />
        </OnboardingProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
};

describe('onboarding tour', () => {
  let postedTourKeys: string[];
  let completedOnboardingTours: string[];

  beforeEach(async () => {
    await i18n.changeLanguage('en');
    localStorage.setItem(TOKEN_KEY, 'fake.jwt.token');
    localStorage.setItem(USER_KEY, JSON.stringify({ user_id: 'u-1', email: 'demo@dealer.bg', created_at: '' }));

    postedTourKeys = [];
    completedOnboardingTours = [];
    vi.stubGlobal('fetch', vi.fn().mockImplementation((url: string, init?: RequestInit) => {
      if (init?.method === 'POST' && url.includes('/onboarding/')) {
        postedTourKeys.push(url.split('/onboarding/')[1]);
        return Promise.resolve(new Response(null, { status: 204 }));
      }
      if (url.includes('/users/me')) {
        return Promise.resolve(jsonResponse(200, buildProfile(completedOnboardingTours)));
      }
      return Promise.resolve(jsonResponse(404, {}));
    }));
  });

  it('auto-starts the dashboard tour and records completion once the last step finishes', async () => {
    renderWithProviders();

    await screen.findByText('Search a car');

    fireEvent.click(screen.getByRole('button', { name: /next/i }));
    await screen.findByText('Your fleet at a glance');

    fireEvent.click(screen.getByRole('button', { name: /next/i }));
    await screen.findByText('Sold performance by model');

    fireEvent.click(screen.getByRole('button', { name: /done/i }));

    await waitFor(() => expect(postedTourKeys).toContain('dashboard'));
    expect(screen.queryByText('Sold performance by model')).not.toBeInTheDocument();
  });

  it('skipping still records the tour as complete', async () => {
    renderWithProviders();

    await screen.findByText('Search a car');
    fireEvent.click(screen.getByLabelText(/skip/i));

    await waitFor(() => expect(postedTourKeys).toContain('dashboard'));
    expect(screen.queryByText('Search a car')).not.toBeInTheDocument();
  });

  it('does not auto-start a tour the user already completed', async () => {
    completedOnboardingTours = ['dashboard'];
    renderWithProviders();

    // The marker always renders regardless of tour state — waiting for it proves
    // the profile fetch has resolved and the auto-start effect has had its chance
    // to run, so an absence check right after is meaningful, not just trivially true.
    await screen.findByText('search area');
    await waitFor(() => expect(screen.queryByText('Search a car')).toBeNull());
  });
});
