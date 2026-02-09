import { SoldPerformanceView, Activity90dView, PriceDistributionView } from '@/types/dashboard';
import { getAuthHeaders } from '@/contexts/AuthContext';

const API_BASE = 'https://bf0a-84-54-153-27.ngrok-free.app/api/dashboard';

export const fetchSoldPerformance = async (): Promise<SoldPerformanceView[]> => {
  const response = await fetch(`${API_BASE}/sold-performance`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });

  if (!response.ok) {
    throw new Error('Failed to fetch sold performance data');
  }

  return response.json();
};

export const fetchActivity90d = async (): Promise<Activity90dView[]> => {
  const response = await fetch(`${API_BASE}/activity-90d`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });

  if (!response.ok) {
    throw new Error('Failed to fetch activity data');
  }

  return response.json();
};

export const fetchPriceDistribution = async (): Promise<PriceDistributionView[]> => {
  const response = await fetch(`${API_BASE}/price-distribution`, {
    headers: { ...getAuthHeaders(), 'ngrok-skip-browser-warning': 'true' },
  });

  if (!response.ok) {
    throw new Error('Failed to fetch price distribution data');
  }

  return response.json();
};
