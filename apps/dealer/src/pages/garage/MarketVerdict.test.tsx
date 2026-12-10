import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import MarketVerdict from './MarketVerdict';
import type { GarageBenchmarkResponse } from '@/services/dashboardApi';
import i18n from '@/i18n';

const benchmark = (over: Partial<GarageBenchmarkResponse>): GarageBenchmarkResponse => ({
  source: 'MANUAL',
  itemId: 1,
  scope: 'SPEC',
  soldCount: 60,
  activeCount: 40,
  priceConfidence: 'GREEN',
  velocityConfidence: 'GREEN',
  verdict: 'ABOVE_MARKET',
  askingPrice: 11500,
  marketLow: 7899,
  marketMid: 9999,
  marketHigh: 12598,
  bandSource: 'SOLD',
  priceDeltaPct: 15,
  pricePercentile: 80,
  expectedDaysToSell: 22,
  expectedDaysToSellP75: 40,
  daysListed: null,
  agePercentile: null,
  medianDaysListed: null,
  slowDaysListed: null,
  stuckDaysListed: null,
  agingVerdict: 'UNKNOWN',
  aging: false,
  purchasePrice: null,
  marginAtAsking: null,
  marginAtMarket: null,
  analyticsLink: null,
  ...over,
});

const typo = benchmark({ verdict: 'OVERPRICED', askingPrice: 120000, priceDeltaPct: 1100, pricePercentile: 100 });

const renderVerdict = (props: Partial<Parameters<typeof MarketVerdict>[0]> & { benchmark: GarageBenchmarkResponse }) =>
  render(
    <MemoryRouter>
      <MarketVerdict loading={false} {...props} />
    </MemoryRouter>,
  );

describe('garage market verdict', () => {
  beforeEach(async () => {
    await i18n.changeLanguage('en');
  });

  it('scores an ordinary price: the verdict with its gap, and the detail lines', () => {
    renderVerdict({ benchmark: benchmark({}) });

    expect(screen.getByText('Above market')).toBeInTheDocument();
    expect(screen.getByText('+15%')).toBeInTheDocument();
    expect(screen.getByText(/22/)).toBeInTheDocument();
    expect(screen.queryByText('Check the price')).not.toBeInTheDocument();
  });

  it('treats a price 100%+ off the market as a typo: one ask, no score', () => {
    const onFixPrice = vi.fn();
    renderVerdict({ benchmark: typo, onFixPrice });

    expect(screen.getByText('Check the price')).toBeInTheDocument();
    // The verdict, the "+1100%" and the percentile would all be scoring a mistyped number.
    expect(screen.queryByText('Well above market')).not.toBeInTheDocument();
    expect(screen.queryByText(/1100/)).not.toBeInTheDocument();
    expect(screen.queryByText(/22/)).not.toBeInTheDocument();
    // What was entered against what comparable cars sell for.
    expect(screen.getByText(/Entered price: €120,000\. Comparable cars sell for €7,899–€12,598\./)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Fix the price' }));
    expect(onFixPrice).toHaveBeenCalledTimes(1);
  });

  it('sends an imported listing back to mobile.bg instead of offering an edit', () => {
    renderVerdict({ benchmark: { ...typo, source: 'IMPORTED' }, imported: true });

    expect(screen.getByText(/comes from your mobile\.bg listing/)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Fix the price' })).not.toBeInTheDocument();
  });
});
