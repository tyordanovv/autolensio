import { render, screen, fireEvent, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Routes, Route, useParams } from 'react-router-dom';
import { beforeEach, describe, expect, it } from 'vitest';
import MarketModels from './MarketModels';
import { DashboardOverviewItem } from '@/types/dashboard';
import i18n from '@/i18n';

const stats = (over: Partial<DashboardOverviewItem['stats']>): DashboardOverviewItem['stats'] => ({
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
  staleSharePct: null,
  staleAfterDays: 90,
  ...over,
});

const item: DashboardOverviewItem = {
  make: 'BMW',
  // Slashes and spaces must survive the round trip through the URL.
  model: '3 Series',
  computedGeneration: 'E90 (2005-2011)',
  inventoryTrap: false,
  stats: stats({}),
};

const quiet: DashboardOverviewItem = {
  make: 'alfa romeo',
  model: 'Giulia',
  computedGeneration: '952',
  inventoryTrap: false,
  stats: stats({ soldCount: 3, activeCount: 2, dtsMedian: 4, dtsConfidence: 'RED', askingGapPct: -13 }),
};

const AnalyticsDetailStub = () => {
  const { make, model, generation } = useParams();
  return <div>detail:{make}|{model}|{generation}</div>;
};

const renderMarket = (data: DashboardOverviewItem[]) =>
  render(
    <MemoryRouter initialEntries={['/']}>
      <Routes>
        <Route path="/" element={<MarketModels data={data} isLoading={false} />} />
        <Route path="/analytics/:make/:model/:generation" element={<AnalyticsDetailStub />} />
      </Routes>
    </MemoryRouter>,
  );

describe('market by model', () => {
  beforeEach(async () => {
    localStorage.clear();
    // The app defaults to Bulgarian; assert against the English strings for readability.
    await i18n.changeLanguage('en');
  });

  it('opens the analytics page straight from the clicked row', async () => {
    renderMarket([item]);

    fireEvent.click(screen.getByRole('link', { name: 'BMW 3 Series E90 (2005-2011)' }));

    await waitFor(() =>
      expect(screen.getByText('detail:BMW|3 Series|E90 (2005-2011)')).toBeInTheDocument(),
    );
  });

  it('puts the most active models first, not the alphabetically first', () => {
    renderMarket([quiet, item]);

    const rows = screen.getAllByRole('link');
    expect(rows[0]).toHaveAccessibleName('BMW 3 Series E90 (2005-2011)');
    expect(rows[1]).toHaveAccessibleName('Alfa Romeo Giulia 952');
  });

  it('keeps thin-data models below reliable ones when sorting by speed', () => {
    renderMarket([quiet, item]);

    fireEvent.click(screen.getByRole('button', { name: /time to sell/i }));

    const rows = screen.getAllByRole('link');
    expect(rows[0]).toHaveAccessibleName('BMW 3 Series E90 (2005-2011)');
  });

  it('phrases a negative asking gap as "below", not as a negative "more"', () => {
    renderMarket([quiet]);

    fireEvent.click(screen.getByRole('radio', { name: /cards/i }));

    const card = screen.getByRole('link', { name: /giulia/i });
    expect(within(card).getByText('Listings ask 13% below what buyers actually pay')).toBeInTheDocument();
  });
});
