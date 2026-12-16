/** The shared Autolensio API (services/api), "/api" included. */
export const API_ROOT = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/+$/, "");

/** The dealer app. A dealer account that signs in here is sent there instead. */
export const DEALER_APP_URL = (import.meta.env.VITE_DEALER_APP_URL ?? "https://dashboard.autolensio.com").replace(/\/+$/, "");

export const SUPPORT_EMAIL = "support@autolensio.com";

/** Highest free-spot count the stepper offers; the largest car transporters carry 10 to 12 cars. */
export const MAX_FREE_SPOTS = 20;
