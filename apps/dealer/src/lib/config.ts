export const API_ROOT = import.meta.env.VITE_API_BASE_URL as string;

/**
 * OAuth 2.0 Web client id from Google Cloud Console (…apps.googleusercontent.com). Must be the same
 * id as the backend's `app.google.client-id` (env GOOGLE_CLIENT_ID), which checks every Google ID
 * token's audience against it. Unset = no "Continue with Google" button anywhere.
 */
export const GOOGLE_CLIENT_ID = ((import.meta.env.VITE_GOOGLE_CLIENT_ID as string | undefined) ?? '').trim();

/**
 * The carriers' app. Carrier accounts sign in there: this app turns them away (their token would
 * only meet 403s from the dealer API) with a link to it.
 */
export const CARRIER_APP_URL = (
  ((import.meta.env.VITE_CARRIER_APP_URL as string | undefined) ?? '').trim() || 'https://tovar.autolensio.com'
).replace(/\/+$/, '');
