import { useMemo } from 'react';
import { keepPreviousData, skipToken, useQuery, useMutation, useQueryClient, type QueryClient } from '@tanstack/react-query';
import type { DashboardOverviewItem } from '@/types/dashboard';
import { fetchDashboardOverview, fetchCarGenerations, fetchCarDetail, fetchUserProfile, completeOnboardingTour, CarDetailFilters, fetchAnalyticsConfigurations, createAnalyticsConfiguration, updateAnalyticsConfiguration, deleteAnalyticsConfiguration, CreateAnalyticsConfigurationRequest, fetchDealerCars, createDealerCar, updateDealerCar, SaveDealerCarRequest, startDealerImport, fetchImportStatus, fetchDealerImports, updateImportedOfferPurchasePrice, refreshImportedOffer, updateEmailPreferences, EmailPreferencesUpdate, fetchGarageBenchmarks, fetchMarketSignals, fetchMarketDepth, fetchTransportLoads, createTransportLoad, updateTransportLoad, closeTransportLoad, deleteTransportLoad, searchTransportTrips, fetchLoadTrips, revealTripContact, isNotFoundError } from '@/services/dashboardApi';
import type { SaveLoadRequest } from '@/lib/transportLoads';
import type { TripContact, TripSearch } from '@/lib/transportTrips';

export const useDashboardOverview = () => {
  return useQuery({
    queryKey: ['dashboardOverview'],
    queryFn: fetchDashboardOverview,
    staleTime: 5 * 60 * 1000,
  });
};

const generationKey = (make: string, model: string, generation: string) =>
  `${make}|${model}|${generation}`.toLowerCase();

/**
 * Whole-generation market stats looked up from the overview, for places that only need a
 * reference figure. Deliberately not `useCarDetail`: every detail request is recorded as an
 * analytics query against the plan's monthly allowance, and a form or a list view must not
 * spend that on the dealer's behalf.
 */
export const useGenerationStats = () => {
  const { data } = useDashboardOverview();
  return useMemo(() => {
    const byKey = new Map<string, DashboardOverviewItem>(
      (data ?? []).map(item => [generationKey(item.make, item.model, item.computedGeneration), item]),
    );
    return (make: string, model: string, generation: string) =>
      make && model && generation ? byKey.get(generationKey(make, model, generation)) : undefined;
  }, [data]);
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
    mutationFn: (update: EmailPreferencesUpdate) => updateEmailPreferences(update),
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

// Market-signal runs change about once a month, so an hour of staleness costs nothing.
export const useMarketSignals = () => {
  return useQuery({
    queryKey: ['marketSignals'],
    queryFn: fetchMarketSignals,
    staleTime: 60 * 60 * 1000,
  });
};

/** Supply cover for every model, shared by dashboard rows, the model page and the garage. */
export const useMarketDepth = () => {
  return useQuery({
    queryKey: ['marketDepth'],
    queryFn: fetchMarketDepth,
    staleTime: 60 * 60 * 1000,
  });
};

/** The dealer's own loads, open and closed. Short staleTime: the reveal count is the news here. */
export const useTransportLoads = () => {
  return useQuery({
    queryKey: ['transportLoads'],
    queryFn: fetchTransportLoads,
    staleTime: 30 * 1000,
  });
};

/** A load changed: its list, and the trips that fit it (other days or another way fit other trips). */
const refreshLoads = (queryClient: QueryClient) =>
  Promise.all([
    queryClient.invalidateQueries({ queryKey: ['transportLoads'] }),
    queryClient.invalidateQueries({ queryKey: ['transportTrips', 'load'] }),
  ]);

export const useCreateTransportLoad = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (data: SaveLoadRequest) => createTransportLoad(data),
    onSuccess: () => refreshLoads(queryClient),
  });
};

export const useUpdateTransportLoad = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ id, data }: { id: number; data: SaveLoadRequest }) => updateTransportLoad(id, data),
    onSuccess: () => refreshLoads(queryClient),
  });
};

export const useCloseTransportLoad = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => closeTransportLoad(id),
    onSuccess: () => refreshLoads(queryClient),
  });
};

export const useDeleteTransportLoad = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => deleteTransportLoad(id),
    onSuccess: () => refreshLoads(queryClient),
  });
};

/**
 * "Курсове на превозвачи": carriers' trips still on the board, filtered as the address says. Free
 * spots move all day, so a short staleTime, and the last list stays up while another filter loads.
 */
export const useTripSearch = (search: TripSearch, enabled = true) => {
  return useQuery({
    queryKey: ['transportTrips', 'search', search.from, search.to, search.after],
    queryFn: () => searchTransportTrips(search),
    staleTime: 30 * 1000,
    placeholderData: keepPreviousData,
    enabled,
  });
};

/** The trips that fit one of the dealer's loads; null asks for nothing. A 404 (not theirs, deleted) is not retried. */
export const useLoadTrips = (loadId: number | null) => {
  return useQuery({
    queryKey: ['transportTrips', 'load', loadId],
    queryFn: loadId == null ? skipToken : () => fetchLoadTrips(loadId),
    staleTime: 30 * 1000,
    retry: (failures, error) => !isNotFoundError(error) && failures < 2,
  });
};

const tripContactKey = (tripId: number) => ['transportTripContact', tripId] as const;

/**
 * A carrier's contact once revealed. Never fetched on its own: every reveal is recorded as a dealer
 * asking, so it only comes from useRevealTripContact. It stays while the card is on screen and for
 * 30 minutes after, so a filter change or a refetch doesn't hide it again.
 */
export const useTripContact = (tripId: number) => {
  return useQuery<TripContact>({ queryKey: tripContactKey(tripId), queryFn: skipToken, gcTime: 30 * 60 * 1000 });
};

export const useRevealTripContact = () => {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (tripId: number) => revealTripContact(tripId),
    onSuccess: (contact, tripId) => queryClient.setQueryData(tripContactKey(tripId), contact),
    // A 404: the trip left the board meanwhile (paused, full, departed). Refresh so it goes.
    onError: (error) => {
      if (isNotFoundError(error)) {
        void queryClient.invalidateQueries({ queryKey: ['transportTrips'] });
        void queryClient.invalidateQueries({ queryKey: ['transportLoads'] });
      }
    },
  });
};
