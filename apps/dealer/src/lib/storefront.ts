// A dealer's mobile.bg storefront: https://<dealer>.mobile.bg. The backend normalizes and
// validates it the same way (StorefrontUrls in autolendio-analytics); this exists so the form
// can accept what dealers actually paste — no scheme, http, a trailing slash, mixed case —
// and reject anything else before it reaches the API.
const STOREFRONT_PATTERN = /^https:\/\/[a-z0-9-]+\.mobile\.bg$/;

/** The canonical storefront URL, or null when the input is not a storefront link. */
export const normalizeStorefrontUrl = (input: string): string | null => {
  let url = input.trim().toLowerCase();
  if (!url) return null;
  if (url.startsWith('//')) url = `https:${url}`;
  else if (url.startsWith('http://')) url = `https://${url.slice('http://'.length)}`;
  else if (!url.startsWith('https://')) url = `https://${url}`;
  url = url.replace(/\/+$/, '');
  return STOREFRONT_PATTERN.test(url) ? url : null;
};
