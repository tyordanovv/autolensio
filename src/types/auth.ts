export interface AuthResponse {
  access_token: string;
  expires_in: number;
  token_type: string;
  user_id: string;
  email: string;
  created_at: string;
  /** Set only by email verification: where onboarding continues (e.g. "/garage?import=1"). */
  next_path?: string;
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
