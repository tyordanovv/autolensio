import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { fetchDashboardOverview, fetchCarGenerations, fetchCarDetail, fetchUserProfile, completeOnboardingTour, CarDetailFilters, fetchAnalyticsConfigurations, createAnalyticsConfiguration, updateAnalyticsConfiguration, deleteAnalyticsConfiguration, CreateAnalyticsConfigurationRequest, fetchDealerCars, createDealerCar, updateDealerCar, SaveDealerCarRequest, startDealerImport, fetchImportStatus, fetchDealerImports, updateImportedOfferPurchasePrice, refreshImportedOffer, updateEmailPreferences, fetchGarageBenchmarks } from '@/services/dashboardApi';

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

export const useUpdateAnalyticsConfiguration = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id: string; data: CreateAnalyticsConfigurationRequest }) =>
      updateAnalyticsConfiguration(id, data),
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

export const useStartImport = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (storefrontUrl: string) => startDealerImport(storefrontUrl),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['dealerImportStatus'] });
      queryClient.invalidateQueries({ queryKey: ['dealerImports'] });
    },
  });
};

export const useImportStatus = (enabled: boolean) => {
  return useQuery({
    queryKey: ['dealerImportStatus'],
    queryFn: fetchImportStatus,
    enabled,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === 'SCANNING' || status === 'IMPORTING' ? 2000 : false;
    },
  });
};

export const useDealerImports = () => {
  return useQuery({
    queryKey: ['dealerImports'],
    queryFn: fetchDealerImports,
    staleTime: 5 * 60 * 1000,
  });
};

export const useUpdateImportedOfferPurchasePrice = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, purchasePrice }: { id: number; purchasePrice: number | null }) =>
      updateImportedOfferPurchasePrice(id, purchasePrice),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['dealerImports'] });
    },
  });
};

export const useRefreshImportedOffer = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => refreshImportedOffer(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['dealerImports'] });
    },
  });
};

// Market verdicts for the whole garage. Deliberately a separate query from the two
// inventory lists: it is slower (it resolves comparables per car) and must never hold
// up rendering the cars themselves, so the page shows inventory first and folds the
// verdicts in as they arrive.
export const useGarageBenchmarks = () => {
  return useQuery({
    queryKey: ['garageBenchmarks'],
    queryFn: fetchGarageBenchmarks,
    staleTime: 5 * 60 * 1000,
  });
};
