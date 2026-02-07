import { useQuery } from '@tanstack/react-query';
import { fetchSoldPerformance, fetchActivity90d, fetchPriceDistribution } from '@/services/dashboardApi';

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
