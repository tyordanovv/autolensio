/**
 * Version of the Terms a user accepts at registration. It is sent to the backend as
 * `acceptedTermsVersion` and stored against the user, so acceptance can be proven later.
 *
 * Bump this whenever the wording of the Terms changes in a way users must re-accept, and keep
 * it in sync with the `version` field of the documents in src/content/legal/.
 */
export const TERMS_VERSION = '2026-07-13-draft';

export const TERMS_PATH = '/terms';
export const PRIVACY_PATH = '/privacy';
