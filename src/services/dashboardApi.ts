import { SoldPerformanceView, Activity90dView, PriceDistributionView, CarGenerationsResponse, CarDetailResponse } from '@/types/dashboard';
import { getAuthHeaders, authFetch } from '@/contexts/AuthContext';
import { API_ROOT } from '@/lib/config';

const API_BASE = `${API_ROOT}/dashboard`;

export const fetchSoldPerformance = async (): Promise<SoldPerformanceView[]> => {
  const response = await authFetch(`${API_BASE}/sold-performance`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });

  if (!response.ok) {
    throw new Error('Failed to fetch sold performance data');
  }

  return response.json();
};

export const fetchActivity90d = async (): Promise<Activity90dView[]> => {
  const response = await authFetch(`${API_BASE}/activity-90d`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });

  if (!response.ok) {
    throw new Error('Failed to fetch activity data');
  }

  return response.json();
};

export const fetchPriceDistribution = async (): Promise<PriceDistributionView[]> => {
  const response = await authFetch(`${API_BASE}/price-distribution`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });

  if (!response.ok) {
    throw new Error('Failed to fetch price distribution data');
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

export interface CarDetailFilters {
  minPs?: number;
  maxPs?: number;
  minYear?: number;
  maxYear?: number;
  minKm?: number;
  maxKm?: number;
  fuel?: string;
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

export const fetchCarDetail = async (make: string, model: string, generation: string, filters?: CarDetailFilters): Promise<CarDetailResponse> => {
  const params = new URLSearchParams();
  if (filters?.minPs != null) params.set('minPs', String(filters.minPs));
  if (filters?.maxPs != null) params.set('maxPs', String(filters.maxPs));
  if (filters?.minYear != null) params.set('minYear', String(filters.minYear));
  if (filters?.maxYear != null) params.set('maxYear', String(filters.maxYear));
  if (filters?.minKm != null) params.set('minKm', String(filters.minKm));
  if (filters?.maxKm != null) params.set('maxKm', String(filters.maxKm));
  if (filters?.fuel) params.set('fuel', filters.fuel);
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
