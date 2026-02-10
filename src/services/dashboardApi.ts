import { SoldPerformanceView, Activity90dView, PriceDistributionView, CarGenerationsResponse, CarDetailResponse } from '@/types/dashboard';
import { getAuthHeaders, authFetch } from '@/contexts/AuthContext';

const API_ROOT = 'https://bf0a-84-54-153-27.ngrok-free.app/api';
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

export const fetchCarDetail = async (make: string, model: string, generation: string): Promise<CarDetailResponse> => {
  const response = await authFetch(`${API_ROOT}/cars/${encodeURIComponent(make)}/${encodeURIComponent(model)}/${encodeURIComponent(generation)}`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });
  if (!response.ok) {
    throw new Error('Failed to fetch car details');
  }
  return response.json();
};
