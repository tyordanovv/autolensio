import { DashboardOverviewItem, CarGenerationsResponse, CarDetailResponse, Confidence } from '@/types/dashboard';
import type { MarketDepth, MarketSignals } from '@/types/market';
import { getAuthHeaders, authFetch } from '@/contexts/AuthContext';
import { API_ROOT } from '@/lib/config';
import type { SaveLoadRequest, TransportLoad } from '@/lib/transportLoads';
import { tripSearchParams, type CarrierTrip, type TripContact, type TripSearch } from '@/lib/transportTrips';

const API_BASE = `${API_ROOT}/dashboard`;

export const fetchDashboardOverview = async (): Promise<DashboardOverviewItem[]> => {
  const response = await authFetch(`${API_BASE}/overview`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });

  if (!response.ok) {
    throw new Error('Failed to fetch dashboard overview');
  }

  return response.json();
};

export const fetchCarGenerations = async (): Promise<CarGenerationsResponse> => {
  const response = await authFetch(`${API_ROOT}/v1/car-generations`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) {
    throw new Error('Failed to fetch car generations');
  }
  return response.json();
};

export interface UserProfile {
  userId: string;
  email: string;
  firstName: string;
  lastName: string;
  createdAt: string;
  planType: string;
  modelLimitPerMonth: number;
  queryLimitPerMonth: number;
  modelsUsedThisMonth?: number;
  queriesUsedThisMonth?: number;
  completedOnboardingTours: string[];
  marketingConsent: boolean;
  marketingConsentUpdatedAt: string | null;
  /** Product notifications about the user's own garage and onboarding — separate from marketing. */
  serviceNotifications: boolean;
  termsAcceptedAt: string | null;
  termsVersion: string | null;
  /** False for an account created with Google that has never set a password. Absent on older backends. */
  hasPassword?: boolean;
  googleLinked?: boolean;
}

export const fetchUserProfile = async (): Promise<UserProfile> => {
  const response = await authFetch(`${API_ROOT}/users/me`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) {
    throw new Error('Failed to fetch user profile');
  }
  return response.json();
};

export const completeOnboardingTour = async (tourKey: string): Promise<void> => {
  const response = await authFetch(`${API_ROOT}/users/me/onboarding/${tourKey}`, {
    method: 'POST',
    headers: getAuthHeaders(),
  });
  if (!response.ok) {
    throw new Error('Failed to record onboarding progress');
  }
};

export interface EmailPreferences {
  email: string;
  marketingConsent: boolean;
  marketingConsentUpdatedAt: string | null;
  serviceNotifications: boolean;
  serviceNotificationsUpdatedAt: string | null;
}

/** Either switch may be omitted to leave it unchanged. */
export interface EmailPreferencesUpdate {
  marketingConsent?: boolean;
  serviceNotifications?: boolean;
}

/** The lists an email footer can unsubscribe from in one click. */
export type EmailList = 'marketing' | 'service';

export const updateEmailPreferences = async (update: EmailPreferencesUpdate): Promise<EmailPreferences> => {
  const response = await authFetch(`${API_ROOT}/users/me/email-preferences`, {
    method: 'PATCH',
    headers: getAuthHeaders(),
    body: JSON.stringify(update),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

const PUBLIC_EMAIL_PREFERENCES_BASE = `${API_ROOT}/public/email-preferences`;

export const fetchPublicEmailPreferences = async (token: string): Promise<EmailPreferences> => {
  const response = await fetch(`${PUBLIC_EMAIL_PREFERENCES_BASE}?token=${encodeURIComponent(token)}`, {
    headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

export const updatePublicEmailPreferences = async (
  token: string,
  update: EmailPreferencesUpdate,
): Promise<EmailPreferences> => {
  const response = await fetch(`${PUBLIC_EMAIL_PREFERENCES_BASE}?token=${encodeURIComponent(token)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
    body: JSON.stringify(update),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

/** What the "Unsubscribe" footer link does: switch one list off, no form. */
export const unsubscribeFromList = async (token: string, list: EmailList): Promise<EmailPreferences> => {
  const response = await fetch(
    `${PUBLIC_EMAIL_PREFERENCES_BASE}/unsubscribe?token=${encodeURIComponent(token)}&list=${list}`,
    { method: 'POST', headers: { 'ngrok-skip-browser-warning': 'true' } },
  );
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

export interface CarDetailFilters {
  minPs?: number;
  maxPs?: number;
  minYear?: number;
  maxYear?: number;
  minKm?: number;
  maxKm?: number;
  fuel?: string;
  gearbox?: string;
  allWheelDrive?: boolean;
}

export interface AnalyticsConfiguration {
  id: string;
  configurationName: string;
  make: string;
  model: string;
  generation: string;
  minPs?: number;
  maxPs?: number;
  minYear?: number;
  maxYear?: number;
  minKm?: number;
  maxKm?: number;
  fuel?: string;
  gearbox?: string;
  allWheelDrive?: boolean;
  createdAt: string;
}

export interface CreateAnalyticsConfigurationRequest {
  configurationName: string;
  make: string;
  model: string;
  generation: string;
  minPs?: number;
  maxPs?: number;
  minYear?: number;
  maxYear?: number;
  minKm?: number;
  maxKm?: number;
  fuel?: string;
  gearbox?: string;
  allWheelDrive?: boolean;
}

export const fetchAnalyticsConfigurations = async (): Promise<AnalyticsConfiguration[]> => {
  const response = await authFetch(`${API_ROOT}/analytics-configurations`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error('Failed to fetch configurations');
  return response.json();
};

export const createAnalyticsConfiguration = async (data: CreateAnalyticsConfigurationRequest): Promise<AnalyticsConfiguration> => {
  const response = await authFetch(`${API_ROOT}/analytics-configurations`, {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(data),
  });
  if (!response.ok) throw new Error('Failed to save configuration');
  return response.json();
};

export const updateAnalyticsConfiguration = async (id: string, data: CreateAnalyticsConfigurationRequest): Promise<AnalyticsConfiguration> => {
  const response = await authFetch(`${API_ROOT}/analytics-configurations/${id}`, {
    method: 'PUT',
    headers: getAuthHeaders(),
    body: JSON.stringify(data),
  });
  if (!response.ok) throw new Error('Failed to update configuration');
  return response.json();
};

export const deleteAnalyticsConfiguration = async (id: string): Promise<void> => {
  const response = await authFetch(`${API_ROOT}/analytics-configurations/${id}`, {
    method: 'DELETE',
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error('Failed to delete configuration');
};

export interface DealerCarResponse {
  id: Long;
  userId: string;
  make: string;
  model: string;
  generation: string | null;
  year: number;
  km: number;
  ps: number;
  fuelType: string | null;
  gearbox: string | null;
  engineSize: string | null;
  color: string | null;
  awd: boolean | null;
  price: number;
  purchasePrice: number | null;
  status: string | null;
  publishedAt: string | null;
  soldAt: string | null;
  daysOnMarket: number | null;
  createdAt: string;
  updatedAt: string;
}

type Long = number;

export interface SaveDealerCarRequest {
  make: string;
  model: string;
  generation?: string;
  year: number;
  km: number;
  ps: number;
  fuelType?: string;
  gearbox?: string;
  engineSize?: string;
  color?: string;
  awd?: boolean;
  price: number;
  purchasePrice?: number;
  status?: string;
  publishedAt?: string;
  soldAt?: string;
}

export const fetchDealerCars = async (): Promise<DealerCarResponse[]> => {
  const response = await authFetch(`${API_ROOT}/dealer/cars`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error('Failed to fetch dealer cars');
  return response.json();
};

const extractApiError = async (response: Response): Promise<string> => {
  try {
    const body = await response.clone().json();
    return body?.message ?? body?.error ?? JSON.stringify(body);
  } catch {
    return await response.text().catch(() => `HTTP ${response.status}`);
  }
};

export const createDealerCar = async (data: SaveDealerCarRequest): Promise<DealerCarResponse> => {
  const response = await authFetch(`${API_ROOT}/dealer/cars`, {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify(data),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

export const updateDealerCar = async (id: number, data: SaveDealerCarRequest): Promise<DealerCarResponse> => {
  const response = await authFetch(`${API_ROOT}/dealer/cars/${id}`, {
    method: 'PUT',
    headers: getAuthHeaders(),
    body: JSON.stringify(data),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

export interface DealerImportStatusResponse {
  status: 'NONE' | 'SCANNING' | 'IMPORTING' | 'COMPLETED' | 'FAILED';
  totalListings: number;
  alreadyKnown: number;
  created: number;
  unmatched: number;
  failed: number;
  delisted: number;
  /** Listings shown as reserved ("капариран") on mobile.bg — recorded as sold. */
  reserved: number;
  /** Some storefront pages failed to load, so nothing was closed out this run. */
  incompleteScan: boolean;
  startedAt: string | null;
  finishedAt: string | null;
  error: string | null;
}

export interface DealerImportedOfferResponse {
  id: number;
  carOfferId: number;
  make: string;
  model: string;
  name: string | null;
  generation: string | null;
  year: number | null;
  km: number | null;
  ps: number | null;
  fuel: string | null;
  gearbox: string | null;
  allWheelDrive: boolean | null;
  price: number | null;
  status: 'FOR_SALE' | 'DELISTED';
  listedAt: string | null;
  delistedAt: string | null;
  /** Days live so far while FOR_SALE; days it took to close once DELISTED. */
  daysListed: number | null;
  photoUrl: string | null;
  offerUrl: string;
  purchasePrice: number | null;
  importedAt: string;
}

/** Which rung of the comparables ladder the verdict below is based on. */
export type ComparableScope = 'SPEC' | 'PS_RELAXED' | 'YEAR_WIDENED' | 'GENERATION';

export type GarageVerdict =
  | 'UNDERPRICED'
  | 'BELOW_MARKET'
  | 'AT_MARKET'
  | 'ABOVE_MARKET'
  | 'OVERPRICED'
  | 'INSUFFICIENT_DATA';

/**
 * How long the car has sat, ranked against the *live* listings it competes with — not
 * against how fast comparable cars sold. Sold days-to-sell cannot see the cars that never
 * sold, so measuring an unsold car against it flags roughly half of all inventory; the
 * percentile cuts behind these verdicts flag a quarter (SLOW) and a tenth (STUCK) of any
 * slice by construction. UNKNOWN means too few live comparables, or no listing date.
 */
export type GarageAgingVerdict = 'FRESH' | 'NORMAL' | 'SLOW' | 'STUCK' | 'UNKNOWN';

/**
 * The filter the verdict was computed over. Never rebuild these values locally — the
 * drill-down must show the same population the verdict came from, and the ladder that
 * picked them lives on the server.
 */
export interface GarageAnalyticsLink extends CarDetailFilters {
  make: string;
  model: string;
  generation: string;
}

export interface GarageBenchmarkResponse {
  source: 'IMPORTED' | 'MANUAL';
  itemId: number;
  scope: ComparableScope | null;
  soldCount: number;
  activeCount: number;
  priceConfidence: Confidence | null;
  velocityConfidence: Confidence | null;
  verdict: GarageVerdict;
  askingPrice: number | null;
  marketLow: number | null;
  marketMid: number | null;
  marketHigh: number | null;
  bandSource: 'SOLD' | 'SOLD_THIN' | 'LISTING_ANCHORED' | null;
  priceDeltaPct: number | null;
  pricePercentile: number | null;
  expectedDaysToSell: number | null;
  expectedDaysToSellP75: number | null;
  daysListed: number | null;
  /** Share of live comparable listings that have been up no longer than this car, 0-100. */
  agePercentile: number | null;
  medianDaysListed: number | null;
  slowDaysListed: number | null;
  stuckDaysListed: number | null;
  agingVerdict: GarageAgingVerdict;
  /** Convenience for `agingVerdict` being SLOW or STUCK. */
  aging: boolean;
  purchasePrice: number | null;
  marginAtAsking: number | null;
  marginAtMarket: number | null;
  analyticsLink: GarageAnalyticsLink | null;
}

const IMPORTS_BASE = `${API_ROOT}/dealer/imports`;

export type StartDealerImportResult =
  | { ok: true; status: DealerImportStatusResponse }
  | { ok: false; alreadyRunning: true };

export const startDealerImport = async (storefrontUrl: string): Promise<StartDealerImportResult> => {
  const response = await authFetch(IMPORTS_BASE, {
    method: 'POST',
    headers: getAuthHeaders(),
    body: JSON.stringify({ storefrontUrl }),
  });
  if (response.status === 409) {
    return { ok: false, alreadyRunning: true };
  }
  if (!response.ok) throw new Error(await extractApiError(response));
  return { ok: true, status: await response.json() };
};

export const fetchImportStatus = async (): Promise<DealerImportStatusResponse> => {
  const response = await authFetch(`${IMPORTS_BASE}/status`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

export const fetchDealerImports = async (): Promise<DealerImportedOfferResponse[]> => {
  const response = await authFetch(IMPORTS_BASE, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

export const updateImportedOfferPurchasePrice = async (
  id: number,
  purchasePrice: number | null,
): Promise<DealerImportedOfferResponse> => {
  const response = await authFetch(`${IMPORTS_BASE}/${id}/purchase-price`, {
    method: 'PATCH',
    headers: getAuthHeaders(),
    body: JSON.stringify({ purchasePrice }),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

// Forces a fresh detail-page fetch for one already-known imported offer, for
// when its price/km/status looks stale — the model may have no scrape run
// scheduled to revisit it, so re-running the whole import is the only other way.
export const refreshImportedOffer = async (id: number): Promise<DealerImportedOfferResponse> => {
  const response = await authFetch(`${IMPORTS_BASE}/${id}/refresh`, {
    method: 'POST',
    headers: getAuthHeaders(),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

// One call for the whole garage rather than one per card: the comparable queries behind it
// are cached per filter server-side, so resolving the inventory together is far cheaper than
// resolving it a card at a time.
export const fetchGarageBenchmarks = async (): Promise<GarageBenchmarkResponse[]> => {
  const response = await authFetch(`${API_ROOT}/dealer/garage/benchmarks`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

/** Builds the analytics deep link for a benchmark, preserving the exact slice it was scored on. */
export const analyticsLinkToPath = (link: GarageAnalyticsLink): string => {
  const params = new URLSearchParams();
  const { make, model, generation, ...filters } = link;
  Object.entries(filters).forEach(([key, value]) => {
    if (value != null && value !== '') params.set(key, String(value));
  });
  const qs = params.toString();
  return `/analytics/${encodeURIComponent(make)}/${encodeURIComponent(model)}/${encodeURIComponent(generation)}${qs ? `?${qs}` : ''}`;
};

export const fetchCarDetail = async (make: string, model: string, generation: string, filters?: CarDetailFilters): Promise<CarDetailResponse> => {
  const params = new URLSearchParams();
  if (filters?.minPs != null) params.set('minPs', String(filters.minPs));
  if (filters?.maxPs != null) params.set('maxPs', String(filters.maxPs));
  if (filters?.minYear != null) params.set('minYear', String(filters.minYear));
  if (filters?.maxYear != null) params.set('maxYear', String(filters.maxYear));
  if (filters?.minKm != null) params.set('minKm', String(filters.minKm));
  if (filters?.maxKm != null) params.set('maxKm', String(filters.maxKm));
  if (filters?.fuel) params.set('fuel', filters.fuel);
  if (filters?.gearbox) params.set('gearbox', filters.gearbox);
  if (filters?.allWheelDrive != null) params.set('allWheelDrive', String(filters.allWheelDrive));
  const qs = params.toString();
  const url = `${API_ROOT}/cars/${encodeURIComponent(make)}/${encodeURIComponent(model)}/${encodeURIComponent(generation)}${qs ? `?${qs}` : ''}`;
  const response = await authFetch(url, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) {
    throw new Error('Failed to fetch car details');
  }
  return response.json();
};

// "Пазарни сигнали" and supply cover. Not metered against the plan: market context, not a model
// query of its own. Both read the latest stored run, which changes about once a month.
export const fetchMarketSignals = async (): Promise<MarketSignals> => {
  const response = await authFetch(`${API_ROOT}/market/signals`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) {
    throw new Error('Failed to fetch market signals');
  }
  return response.json();
};

export const fetchMarketDepth = async (): Promise<MarketDepth> => {
  const response = await authFetch(`${API_ROOT}/market/signals/depth`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) {
    throw new Error('Failed to fetch market depth');
  }
  return response.json();
};

// Loads ("заявки за превоз"): the dealer's own cars to move, seen by every carrier, those whose trips pass by first.
const LOADS_BASE = `${API_ROOT}/transport/loads`;

export const fetchTransportLoads = async (): Promise<TransportLoad[]> => {
  const response = await authFetch(LOADS_BASE, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error('Failed to fetch transport loads');
  const loads: TransportLoad[] = await response.json();
  // An API from before dealers could search trips sends null here.
  return loads.map((load) => ({ ...load, matchingTripIds: load.matchingTripIds ?? [] }));
};

export const createTransportLoad = async (data: SaveLoadRequest): Promise<TransportLoad> => {
  const response = await authFetch(LOADS_BASE, {
    method: 'POST',
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
    body: JSON.stringify(data),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

/** Only an open load can be edited: the API answers 400 for a closed one. */
export const updateTransportLoad = async (id: number, data: SaveLoadRequest): Promise<TransportLoad> => {
  const response = await authFetch(`${LOADS_BASE}/${id}`, {
    method: 'PUT',
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
    body: JSON.stringify(data),
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

/** "Намерих превоз": carriers stop seeing it; it stays in the dealer's list. */
export const closeTransportLoad = async (id: number): Promise<TransportLoad> => {
  const response = await authFetch(`${LOADS_BASE}/${id}/close`, {
    method: 'POST',
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error(await extractApiError(response));
  return response.json();
};

export const deleteTransportLoad = async (id: number): Promise<void> => {
  const response = await authFetch(`${LOADS_BASE}/${id}`, {
    method: 'DELETE',
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new Error(await extractApiError(response));
};

/** A failed transport call that keeps the status, so a 404 (gone meanwhile) can be told from an outage. */
export class TransportApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
    this.name = 'TransportApiError';
  }
}

export const isNotFoundError = (error: unknown): boolean => error instanceof TransportApiError && error.status === 404;

/** The carriers' trips that fit one of the dealer's own loads, soonest first; another dealer's load is 404. */
export const fetchLoadTrips = async (loadId: number): Promise<CarrierTrip[]> => {
  const response = await authFetch(`${LOADS_BASE}/${loadId}/trips`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new TransportApiError(response.status, await extractApiError(response));
  return response.json();
};

// Trips ("курсове"): carriers' trips still on the board (active, a free spot, not yet left), soonest first.
const TRIPS_BASE = `${API_ROOT}/transport/trips`;

export const searchTransportTrips = async (search: TripSearch): Promise<CarrierTrip[]> => {
  const query = tripSearchParams(search).toString();
  const response = await authFetch(query ? `${TRIPS_BASE}?${query}` : TRIPS_BASE, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new TransportApiError(response.status, await extractApiError(response));
  return response.json();
};

/**
 * "Покажи контакта": the carrier's company, phone and email. The API records every reveal: it is
 * how carriers (and we) see that dealers call. 404 when the trip left the board meanwhile (paused,
 * full, departed or deleted).
 */
export const revealTripContact = async (tripId: number): Promise<TripContact> => {
  const response = await authFetch(`${TRIPS_BASE}/${tripId}/contact`, {
    method: 'POST',
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) throw new TransportApiError(response.status, await extractApiError(response));
  return response.json();
};
