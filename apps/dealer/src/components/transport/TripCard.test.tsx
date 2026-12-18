import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import i18n from '@/i18n';
import type { TransportLoad } from '@/lib/transportLoads';
import type { CarrierTrip } from '@/lib/transportTrips';
import { TransportApiError } from '@/services/dashboardApi';
import { TripCard } from './TripCard';

const { revealTripContact, toastError } = vi.hoisted(() => ({ revealTripContact: vi.fn(), toastError: vi.fn() }));

vi.mock('@/services/dashboardApi', async (importOriginal) => ({
  ...(await importOriginal<typeof import('@/services/dashboardApi')>()),
  revealTripContact,
}));
vi.mock('sonner', () => ({ toast: { error: toastError, success: vi.fn() } }));

const TODAY = '2026-12-18';

const trip = (patch: Partial<CarrierTrip> = {}): CarrierTrip => ({
  id: 3,
  carrierCompanyName: 'Trans Logistic Ltd',
  carrierCity: 'Plovdiv',
  carrierVerified: true,
  stops: [
    { position: 0, countryCode: 'DE', city: 'Munich' },
    { position: 1, countryCode: 'AT', city: 'Vienna' },
    { position: 2, countryCode: 'BG', city: 'Sofia' },
  ],
  departureDate: '2026-12-20',
  freeSpots: 3,
  capacity: 8,
  pricePerCar: 450,
  ...patch,
});

const load = { id: 7, fromCity: 'Munich', toCity: 'Sofia' } as TransportLoad;

const renderCard = (card: CarrierTrip, fits?: TransportLoad[]) =>
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <TripCard trip={card} today={TODAY} fits={fits} />
    </QueryClientProvider>,
  );

describe('a carrier trip card', () => {
  beforeEach(async () => {
    revealTripContact.mockReset();
    toastError.mockReset();
    await i18n.changeLanguage('en');
  });

  it('says when it leaves, where it stops, the price, the free spots and who drives', () => {
    renderCard(trip(), [load]);

    expect(screen.getByRole('heading', { name: 'Munich → Sofia' })).toBeInTheDocument();
    expect(screen.getByText(/Leaves Sun 20 Dec/)).toBeInTheDocument();
    expect(screen.getByText('in 2 days')).toBeInTheDocument();
    expect(screen.getByText('Vienna')).toBeInTheDocument();
    expect(screen.getByText('€450')).toBeInTheDocument();
    expect(screen.getByText('of 8 on the transporter')).toBeInTheDocument();
    expect(screen.getByText('Trans Logistic Ltd')).toBeInTheDocument();
    expect(screen.getByText('Verified company')).toBeInTheDocument();
    expect(screen.getByText('Fits your request Munich → Sofia')).toBeInTheDocument();
  });

  it('says so when the company is not checked and the price is open', () => {
    renderCard(trip({ carrierVerified: false, pricePerCar: null }));

    expect(screen.getByText('Unverified company')).toBeInTheDocument();
    expect(screen.getByText('Price negotiable')).toBeInTheDocument();
  });

  it('reveals the contact on request and moves focus to the phone', async () => {
    revealTripContact.mockResolvedValue({ companyName: 'Trans Logistic Ltd', phone: '+359 88 123 4567', email: 'office@trans.example' });
    renderCard(trip());

    fireEvent.click(screen.getByRole('button', { name: 'Show contact' }));

    const phone = await screen.findByRole('link', { name: 'Call: +359 88 123 4567' });
    expect(revealTripContact).toHaveBeenCalledWith(3);
    expect(phone).toHaveAttribute('href', 'tel:+359881234567');
    await waitFor(() => expect(phone).toHaveFocus());
    expect(screen.getByRole('link', { name: 'Email: office@trans.example' })).toHaveAttribute('href', 'mailto:office@trans.example');
    expect(screen.queryByRole('button', { name: 'Show contact' })).not.toBeInTheDocument();
  });

  it('says the trip has left the board when the API no longer has it', async () => {
    revealTripContact.mockRejectedValue(new TransportApiError(404, 'Not found'));
    renderCard(trip());

    fireEvent.click(screen.getByRole('button', { name: 'Show contact' }));

    await waitFor(() =>
      expect(toastError).toHaveBeenCalledWith('This trip is no longer on the board.', { id: 'trip-contact-3' }),
    );
    expect(screen.getByRole('button', { name: 'Show contact' })).toBeEnabled();
  });
});
