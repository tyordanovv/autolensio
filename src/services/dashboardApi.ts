import { DashboardOverviewItem, CarGenerationsResponse, CarDetailResponse } from '@/types/dashboard';
import { getAuthHeaders, authFetch } from '@/contexts/AuthContext';
import { API_ROOT } from '@/lib/config';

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
  termsAcceptedAt: string | null;
  termsVersion: string | null;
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
}

export const updateEmailPreferences = async (marketingConsent: boolean): Promise<EmailPreferences> => {
  const response = await authFetch(`${API_ROOT}/users/me/email-preferences`, {
    method: 'PATCH',
    headers: getAuthHeaders(),
    body: JSON.stringify({ marketingConsent }),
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
  marketingConsent: boolean,
): Promise<EmailPreferences> => {
  const response = await fetch(`${PUBLIC_EMAIL_PREFERENCES_BASE}?token=${encodeURIComponent(token)}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', 'ngrok-skip-browser-warning': 'true' },
    body: JSON.stringify({ marketingConsent }),
  });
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
  year: number | null;
  km: number | null;
  price: number | null;
  status: 'FOR_SALE' | 'DELISTED';
  delistedAt: string | null;
  photoUrl: string | null;
  offerUrl: string;
  purchasePrice: number | null;
  importedAt: string;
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
