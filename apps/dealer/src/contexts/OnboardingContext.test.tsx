import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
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

// Stand-ins for the data-tour targets each tour steps through — TourStep only
// renders a step once its target actually exists in the DOM. Each page gets its
// own OnboardingProvider instance, matching how DashboardLayout wraps every real
// page — this is what makes cross-page chaining (via router navigation state)
// something these tests can actually exercise, not just assert about in theory.
const DashboardStub = () => {
  useAutoStartTour('dashboard', true);
  return (
    <>
      <div data-tour="dashboard-search">search area</div>
      <div data-tour="dashboard-stats">stats area</div>
      <div data-tour="dashboard-sold-table">sold table area</div>
    </>
  );
};

const SearchStub = () => {
  useAutoStartTour('search', true);
  return (
    <>
      <div data-tour="search-picker">picker area</div>
      <div data-tour="search-cta">cta area</div>
    </>
  );
};

const renderApp = (initialPath = '/') => {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path="/" element={<OnboardingProvider><DashboardStub /></OnboardingProvider>} />
          <Route path="/analytics" element={<OnboardingProvider><SearchStub /></OnboardingProvider>} />
        </Routes>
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

  const finishDashboardTourThroughStepThree = async () => {
    // Page order, top to bottom: the summary tiles, then the search heading the list, then the list.
    await screen.findByText('The market at a glance');
    fireEvent.click(screen.getByRole('button', { name: /next/i }));
    await screen.findByText('Search a car');
    fireEvent.click(screen.getByRole('button', { name: /next/i }));
    await screen.findByText('Market by model');
  };

  it('auto-starts the dashboard tour, and finishing its last step leads into the search tour on /analytics', async () => {
    renderApp();
    await finishDashboardTourThroughStepThree();

    fireEvent.click(screen.getByRole('button', { name: /next: search/i }));

    await waitFor(() => expect(postedTourKeys).toContain('dashboard'));
    await screen.findByText('Pick a spec');
    expect(screen.queryByText('Market by model')).not.toBeInTheDocument();
  });

  it('does not chain into the next tour if it is already completed', async () => {
    completedOnboardingTours = ['search'];
    renderApp();
    await finishDashboardTourThroughStepThree();

    fireEvent.click(screen.getByRole('button', { name: /done/i }));

    await waitFor(() => expect(postedTourKeys).toContain('dashboard'));
    expect(screen.queryByText('Market by model')).not.toBeInTheDocument();
    expect(screen.queryByText('Pick a spec')).not.toBeInTheDocument();
  });

  it('skipping still records the tour as complete, without chaining into the next one', async () => {
    renderApp();

    await screen.findByText('The market at a glance');
    fireEvent.click(screen.getByLabelText(/skip/i));

    await waitFor(() => expect(postedTourKeys).toContain('dashboard'));
    expect(screen.queryByText('The market at a glance')).not.toBeInTheDocument();
    expect(screen.queryByText('Pick a spec')).not.toBeInTheDocument();
  });

  it('does not auto-start a tour the user already completed', async () => {
    completedOnboardingTours = ['dashboard'];
    renderApp();

    // The marker always renders regardless of tour state — waiting for it proves
    // the profile fetch has resolved and the auto-start effect has had its chance
    // to run, so an absence check right after is meaningful, not just trivially true.
    await screen.findByText('search area');
    await waitFor(() => expect(screen.queryByText('Search a car')).toBeNull());
  });
});
