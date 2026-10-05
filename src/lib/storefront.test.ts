import { describe, expect, it } from 'vitest';
import { normalizeStorefrontUrl } from './storefront';

describe('normalizeStorefrontUrl', () => {
  it('accepts what dealers actually paste', () => {
    expect(normalizeStorefrontUrl('https://autotrade95.mobile.bg')).toBe('https://autotrade95.mobile.bg');
    expect(normalizeStorefrontUrl(' AutoTrade95.mobile.bg/ ')).toBe('https://autotrade95.mobile.bg');
    expect(normalizeStorefrontUrl('http://autotrade95.mobile.bg')).toBe('https://autotrade95.mobile.bg');
  });

  it('rejects anything that is not a storefront', () => {
    expect(normalizeStorefrontUrl('')).toBeNull();
    expect(normalizeStorefrontUrl('https://www.mobile.bg/obiava-11784235755537261')).toBeNull();
    expect(normalizeStorefrontUrl('https://autotrade95.mobile.bg.evil.com')).toBeNull();
    expect(normalizeStorefrontUrl('https://cars.bg')).toBeNull();
  });
});
