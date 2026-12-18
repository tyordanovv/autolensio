export interface AuthResponse {
  access_token: string;
  expires_in: number;
  token_type: string;
  user_id: string;
  email: string;
  /** Carriers sign in at the carriers' app, not here. */
  account_type?: 'DEALER' | 'CARRIER';
  created_at: string;
  /** Set only by email verification: where onboarding continues (e.g. "/garage?import=1"). */
  next_path?: string;
  /** Renews the session through POST /auth/refresh (src/lib/session.ts). Each one works once. */
  refresh_token?: string | null;
}

export interface AuthenticateUserRequest {
  email: string;
  password: string;
}

export interface RegisterUserRequest {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
  phone: string;
  officialDealer: boolean;
  dealershipName?: string | null;
  dealershipCity?: string | null;
  /**
   * Version of the Terms the user ticked at registration (see TERMS_VERSION in src/lib/legal.ts).
   * The backend stores it with a timestamp so acceptance can be evidenced later, and should
   * reject a registration whose version is missing or not the current one.
   */
  acceptedTermsVersion: string;
  /** Opt-in to marketing/campaign emails. The registration checkbox defaults checked. */
  marketingConsent: boolean;
  /**
   * Optional mobile.bg storefront (https://<dealer>.mobile.bg). Held until the email is
   * verified, then imported into the garage automatically.
   */
  storefrontUrl?: string | null;
}

export interface ErrorResponse {
  error: string;
  message: string;
  timestamp: string;
  // Validation failures carry per-field messages under details.errors
  details?: { errors?: Record<string, string> } & Record<string, unknown>;
}

export interface User {
  user_id: string;
  email: string;
  created_at: string;
}

export type GoogleAccountLink = 'ALREADY_LINKED' | 'LINKED' | 'LINKED_AND_VERIFIED';

/** POST /auth/google — the Google account is signed in, or registration must be completed. */
export type GoogleSignInResponse =
  | {
      status: 'AUTHENTICATED';
      auth: AuthResponse;
      /** What this sign-in did to the account: linked just now, or linked + verified (old password removed). */
      account_link?: GoogleAccountLink;
    }
  | {
      status: 'REGISTRATION_REQUIRED';
      /** Short-lived proof of the verified Google identity, sent back with the completion form. */
      signup_token: string;
      email: string;
      first_name?: string | null;
      last_name?: string | null;
    };

export type GoogleSignInOutcome =
  | { status: 'AUTHENTICATED'; nextPath: string | null; link: GoogleAccountLink }
  | { status: 'REGISTRATION_REQUIRED'; signupToken: string; email: string; firstName: string; lastName: string };

/**
 * POST /auth/google/register — the registration form's profile fields. No email (the backend
 * takes it from the signup token) and no password.
 */
export interface GoogleRegisterRequest extends Omit<RegisterUserRequest, 'email' | 'password'> {
  signupToken: string;
}
