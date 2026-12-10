import { API_ROOT } from '@/lib/config';

const TRACKING_PARAMS = ['et', 'utm_source', 'utm_medium', 'utm_campaign', 'utm_content', 'utm_term'];

/**
 * Email click capture. Every link in our emails carries `et=<token>` (plus UTM tags); on the
 * first load we report the token once, then strip all of it from the address bar, so a link the
 * dealer copies or shares onward carries no token and no campaign noise.
 *
 * Runs before the router mounts, which matters for links behind the login wall: the stripped
 * URL is what ProtectedRoute remembers and returns to after sign-in.
 */
export function captureEmailClick(): void {
  const url = new URL(window.location.href);
  const token = url.searchParams.get('et');
  if (token) {
    // Fire-and-forget: a tracking hiccup must never delay or break the page.
    fetch(`${API_ROOT}/public/email-tracking/${encodeURIComponent(token)}/click`, {
      method: 'POST',
      keepalive: true,
      headers: { 'ngrok-skip-browser-warning': 'true' },
    }).catch(() => {});
  }
  if (!TRACKING_PARAMS.some((param) => url.searchParams.has(param))) return;
  TRACKING_PARAMS.forEach((param) => url.searchParams.delete(param));
  window.history.replaceState(window.history.state, '', `${url.pathname}${url.search}${url.hash}`);
}
