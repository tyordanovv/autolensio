import { useQuery } from '@tanstack/react-query';
import { fetchDashboard, fetchCarGenerations } from '@/services/dashboardApi';

export const useDashboard = () => {
  return useQuery({
    queryKey: ['dashboard'],
    queryFn: fetchDashboard,
    staleTime: 5 * 60 * 1000, // 5 minutes
  });
};

export const useCarGenerations = () => {
  return useQuery({
    queryKey: ['carGenerations'],
    queryFn: fetchCarGenerations,
    staleTime: 30 * 60 * 1000, // 30 minutes
  });
};
