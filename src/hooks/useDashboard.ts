import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { fetchDashboardOverview, fetchCarGenerations, fetchCarDetail, fetchUserProfile, completeOnboardingTour, CarDetailFilters, fetchAnalyticsConfigurations, createAnalyticsConfiguration, deleteAnalyticsConfiguration, CreateAnalyticsConfigurationRequest, fetchDealerCars, createDealerCar, updateDealerCar, SaveDealerCarRequest, updateEmailPreferences } from '@/services/dashboardApi';

export const useDashboardOverview = () => {
  return useQuery({
    queryKey: ['dashboardOverview'],
    queryFn: fetchDashboardOverview,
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

export const useCompleteOnboardingTour = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (tourKey: string) => completeOnboardingTour(tourKey),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['userProfile'] });
    },
  });
};

export const useUpdateEmailPreferences = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (marketingConsent: boolean) => updateEmailPreferences(marketingConsent),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['userProfile'] });
    },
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

export const useAnalyticsConfigurations = () => {
  return useQuery({
    queryKey: ['analyticsConfigurations'],
    queryFn: fetchAnalyticsConfigurations,
    staleTime: 5 * 60 * 1000,
  });
};

export const useCreateAnalyticsConfiguration = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: CreateAnalyticsConfigurationRequest) => createAnalyticsConfiguration(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['analyticsConfigurations'] });
    },
  });
};

export const useDeleteAnalyticsConfiguration = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: string) => deleteAnalyticsConfiguration(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['analyticsConfigurations'] });
    },
  });
};

export const useDealerCars = () => {
  return useQuery({
    queryKey: ['dealerCars'],
    queryFn: fetchDealerCars,
    staleTime: 5 * 60 * 1000,
  });
};

export const useCreateDealerCar = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: SaveDealerCarRequest) => createDealerCar(data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['dealerCars'] });
    },
  });
};

export const useUpdateDealerCar = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id: number; data: SaveDealerCarRequest }) => updateDealerCar(id, data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['dealerCars'] });
    },
  });
};
