import { afterEach, describe, expect, it, vi } from 'vitest';

vi.mock('@/lib/config', () => ({ API_ROOT: 'https://api.test/api' }));

import { captureEmailClick } from './emailTracking';

describe('captureEmailClick', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    window.history.replaceState(null, '', '/');
  });

  it('reports the click once and strips the token and UTM tags, keeping the real query', () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(null, { status: 204 }));
    window.history.replaceState(null, '', '/garage?car=imported:12&utm_source=email&utm_campaign=import_done&et=tok123#top');

    captureEmailClick();

    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(fetchMock.mock.calls[0][0]).toBe('https://api.test/api/public/email-tracking/tok123/click');
    expect(window.location.pathname + window.location.search + window.location.hash).toBe('/garage?car=imported%3A12#top');
  });

  it('does nothing on an ordinary visit', () => {
    const fetchMock = vi.spyOn(globalThis, 'fetch');
    window.history.replaceState(null, '', '/analytics/BMW/X5/G05?minPs=250');

    captureEmailClick();

    expect(fetchMock).not.toHaveBeenCalled();
    expect(window.location.search).toBe('?minPs=250');
  });
});
