import { describe, expect, it } from 'vitest';
import { bucketLowerBound, formatEur, formatMake, fuelKey, gearboxKey, sortByBucket } from './format';

describe('chart buckets', () => {
  it('orders price buckets cheapest first, whatever order the API sends them in', () => {
    const api = ['12-14k', '9-10k', '10-12k', '7-8k', '6-7k', '8-9k', '4-5k', '14-16k', '3-4k', '5-6k', '16-18k', '20-25k'];
    expect(sortByBucket(api, b => b)).toEqual(
      ['3-4k', '4-5k', '5-6k', '6-7k', '7-8k', '8-9k', '9-10k', '10-12k', '12-14k', '14-16k', '16-18k', '20-25k'],
    );
  });

  it('puts the open-ended top bucket last and reads "k" from either end', () => {
    expect(bucketLowerBound('250k+')).toBe(250_000);
    expect(bucketLowerBound('160-180k')).toBe(160_000);
    expect(sortByBucket(['250k+', '20-30k', '200-250k'], b => b)).toEqual(['20-30k', '200-250k', '250k+']);
  });
});

describe('formatMake', () => {
  it('writes makes the way the brands do', () => {
    expect(formatMake('bmw')).toBe('BMW');
    expect(formatMake('alfa romeo')).toBe('Alfa Romeo');
    expect(formatMake('mercedes-benz')).toBe('Mercedes-Benz');
    expect(formatMake('Dongfeng')).toBe('Dongfeng');
  });
});

describe('formatEur', () => {
  it('uses one money format per language', () => {
    // Bulgarian groups thousands with a (no-break) space, and only from five digits up.
    expect(formatEur(9100, 'bg').replace(/\s/g, ' ')).toBe('9100 €');
    expect(formatEur(12397, 'bg').replace(/\s/g, ' ')).toBe('12 397 €');
    expect(formatEur(9100, 'en')).toBe('€9,100');
    expect(formatEur(null, 'bg')).toBe('—');
  });
});

describe('option keys', () => {
  it('normalises the case the listings arrive in', () => {
    expect(gearboxKey('Manual')).toBe('manual');
    expect(gearboxKey('semi-automatic')).toBe('semiAutomatic');
    expect(fuelKey('plug-in')).toBe('pluginHybrid');
    expect(fuelKey('Diesel')).toBe('diesel');
  });
});
