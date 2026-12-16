import { DEALER_APP_URL } from "./config";

/**
 * Version of the Terms accepted at registration, sent as `acceptedTermsVersion`. The API rejects a
 * registration whose version differs from its `app.legal-terms-version`, so this must stay equal
 * to the API's value and to the dealer app's TERMS_VERSION (apps/dealer/src/lib/legal.ts): all
 * three change in the same commit.
 */
export const TERMS_VERSION = "2026-07-13-draft";

/** One set of documents for the whole platform, published by the dealer app. */
export const TERMS_URL = `${DEALER_APP_URL}/terms`;
export const PRIVACY_URL = `${DEALER_APP_URL}/privacy`;
