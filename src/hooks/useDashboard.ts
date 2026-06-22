import { useQuery } from '@tanstack/react-query';
import { fetchSoldPerformance, fetchActivity90d, fetchPriceDistribution, fetchCarGenerations, fetchCarDetail, fetchUserProfile, CarDetailFilters } from '@/services/dashboardApi';

export const useSoldPerformance = () => {
  return useQuery({
    queryKey: ['soldPerformance'],
    queryFn: fetchSoldPerformance,
    staleTime: 5 * 60 * 1000,
  });
};

export const useActivity90d = () => {
  return useQuery({
    queryKey: ['activity90d'],
    queryFn: fetchActivity90d,
    staleTime: 5 * 60 * 1000,
  });
};

export const usePriceDistribution = () => {
  return useQuery({
    queryKey: ['priceDistribution'],
    queryFn: fetchPriceDistribution,
    staleTime: 5 * 60 * 1000,
  });
};

export const useCarGenerations = () => {
  return useQuery({
    queryKey: ['carGenerations'],
    queryFn: fetchCarGenerations,
    staleTime: 24 * 60 * 60 * 1000, // 24h - data rarely changes
    gcTime: 24 * 60 * 60 * 1000,
  });
};

export const useUserProfile = () => {
  return useQuery({
    queryKey: ['userProfile'],
    queryFn: fetchUserProfile,
    staleTime: 5 * 60 * 1000,
  });
};

export const useCarDetail = (make: string, model: string, generation: string, filters?: CarDetailFilters) => {
  return useQuery({
    queryKey: ['carDetail', make, model, generation, filters],
    queryFn: () => fetchCarDetail(make, model, generation, filters),
    enabled: !!make && !!model && !!generation,
    staleTime: 5 * 60 * 1000,
  });
};
