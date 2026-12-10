export const API_ROOT = import.meta.env.VITE_API_BASE_URL as string;

/**
 * OAuth 2.0 Web client id from Google Cloud Console (…apps.googleusercontent.com). Must be the same
 * id as the backend's `app.google.client-id` (env GOOGLE_CLIENT_ID), which checks every Google ID
 * token's audience against it. Unset = no "Continue with Google" button anywhere.
 */
export const GOOGLE_CLIENT_ID = ((import.meta.env.VITE_GOOGLE_CLIENT_ID as string | undefined) ?? '').trim();
