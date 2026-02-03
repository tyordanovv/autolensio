import { DashboardResponse, CarGenerationsResponse } from '@/types/dashboard';
import { getAuthHeaders } from '@/contexts/AuthContext';
import { mockDashboardData, mockCarGenerations } from './mockData';

const USE_MOCK = true; // Toggle for development

export const fetchDashboard = async (): Promise<DashboardResponse> => {
  if (USE_MOCK) {
    // Simulate network delay
    await new Promise((resolve) => setTimeout(resolve, 800));
    return mockDashboardData;
  }

  const response = await fetch('/api/dashboard', {
    headers: getAuthHeaders(),
  });

  if (!response.ok) {
    throw new Error('Failed to fetch dashboard data');
  }

  return response.json();
};

export const fetchCarGenerations = async (): Promise<CarGenerationsResponse> => {
  if (USE_MOCK) {
    await new Promise((resolve) => setTimeout(resolve, 500));
    return mockCarGenerations;
  }

  const response = await fetch('/api/v1/car-generations', {
    headers: getAuthHeaders(),
  });

  if (!response.ok) {
    throw new Error('Failed to fetch car generations');
  }

  return response.json();
};
