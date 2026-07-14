import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route, useParams } from 'react-router-dom';
import { beforeEach, describe, expect, it } from 'vitest';
import SoldPerformanceTable from './SoldPerformanceTable';
import { DashboardOverviewItem } from '@/types/dashboard';
import i18n from '@/i18n';

const item: DashboardOverviewItem = {
  make: 'BMW',
  // Slashes and spaces must survive the round trip through the URL.
  model: '3 Series',
  computedGeneration: 'E90 (2005-2011)',
  inventoryTrap: false,
  stats: {
    soldCount: 42,
    activeCount: 17,
    dtsMedian: 30,
    dtsP25: 20,
    dtsP75: 45,
    dtsConfidence: 'GREEN',
    priceP25: 8000,
    priceMedian: 11000,
    priceP75: 14000,
    askingMedian: 12000,
    askingGapPct: 9,
    priceConfidence: 'GREEN',
  },
};

const AnalyticsDetailStub = () => {
  const { make, model, generation } = useParams();
  return <div>detail:{make}|{model}|{generation}</div>;
};

const renderTable = () =>
  render(
    <MemoryRouter initialEntries={['/']}>
      <Routes>
        <Route path="/" element={<SoldPerformanceTable data={[item]} isLoading={false} />} />
        <Route path="/analytics/:make/:model/:generation" element={<AnalyticsDetailStub />} />
      </Routes>
    </MemoryRouter>,
  );

describe('sold performance row navigation', () => {
  beforeEach(async () => {
    // The app defaults to Bulgarian; assert against the English strings for readability.
    await i18n.changeLanguage('en');
  });

  it('opens the analytics page for the clicked make/model/generation', async () => {
    renderTable();

    fireEvent.click(screen.getByRole('button', { name: 'BMW 3 Series E90 (2005-2011)' }));

    const cta = await screen.findByRole('button', { name: /open analytics/i });
    fireEvent.click(cta);

    await waitFor(() =>
      expect(screen.getByText('detail:BMW|3 Series|E90 (2005-2011)')).toBeInTheDocument(),
    );
  });

  it('summarises the configuration in the dialog before navigating', async () => {
    renderTable();

    fireEvent.click(screen.getByRole('button', { name: 'BMW 3 Series E90 (2005-2011)' }));

    const dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveTextContent('E90 (2005-2011)');
    expect(dialog).toHaveTextContent('17'); // active listings
    expect(dialog).toHaveTextContent('~30 days');
    expect(dialog).toHaveTextContent('€11,000');
  });
});
