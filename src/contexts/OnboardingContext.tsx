import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import { useUserProfile, useCompleteOnboardingTour } from '@/hooks/useDashboard';
import { TourId, findTour } from '@/config/tours';
import TourStep from '@/components/onboarding/TourStep';

interface OnboardingContextValue {
  activeTourId: TourId | null;
  activeStepIndex: number;
  completedTours: Set<string>;
  isProfileLoading: boolean;
  startTour: (id: TourId) => void;
  next: () => void;
  prev: () => void;
  skip: () => void;
}

const OnboardingContext = createContext<OnboardingContextValue | null>(null);

export const OnboardingProvider = ({ children }: { children: ReactNode }) => {
  const { data: profile, isLoading: isProfileLoading } = useUserProfile();
  const completeTour = useCompleteOnboardingTour();
  const location = useLocation();
  const [activeTourId, setActiveTourId] = useState<TourId | null>(null);
  const [activeStepIndex, setActiveStepIndex] = useState(0);

  const completedTours = useMemo(() => new Set(profile?.completedOnboardingTours ?? []), [profile]);

  const startTour = useCallback((id: TourId) => {
    setActiveTourId(id);
    setActiveStepIndex(0);
  }, []);

  // The replay menu can request a tour whose page isn't the one currently mounted
  // — DashboardLayout (and this provider with it) remounts on every route change,
  // so plain component state can't carry a "start this tour" instruction across
  // the navigation. Router state does, and it's read again on every mount here.
  useEffect(() => {
    const requestedTourId = (location.state as { startTour?: TourId } | null)?.startTour;
    if (requestedTourId) {
      startTour(requestedTourId);
    }
  }, [location.state, startTour]);

  // Skipping still records the tour as done — an onboarding popup that reappears
  // every time you dismiss it is a much worse experience than one that stays gone.
  const finish = useCallback(() => {
    if (activeTourId) {
      completeTour.mutate(activeTourId);
    }
    setActiveTourId(null);
    setActiveStepIndex(0);
  }, [activeTourId, completeTour]);

  const next = useCallback(() => {
    const tour = activeTourId ? findTour(activeTourId) : undefined;
    if (!tour) return;
    if (activeStepIndex + 1 >= tour.steps.length) {
      finish();
    } else {
      setActiveStepIndex(i => i + 1);
    }
  }, [activeTourId, activeStepIndex, finish]);

  const prev = useCallback(() => {
    setActiveStepIndex(i => Math.max(0, i - 1));
  }, []);

  const value = useMemo<OnboardingContextValue>(() => ({
    activeTourId,
    activeStepIndex,
    completedTours,
    isProfileLoading,
    startTour,
    next,
    prev,
    skip: finish,
  }), [activeTourId, activeStepIndex, completedTours, isProfileLoading, startTour, next, prev, finish]);

  return (
    <OnboardingContext.Provider value={value}>
      {children}
      <TourStep />
    </OnboardingContext.Provider>
  );
};

export const useOnboarding = () => {
  const ctx = useContext(OnboardingContext);
  if (!ctx) {
    throw new Error('useOnboarding must be used within an OnboardingProvider');
  }
  return ctx;
};

/**
 * Starts `tourId` the first time `ready` is true and the tour isn't already
 * completed. Also waits out the profile fetch itself — `completedTours` reads
 * as an empty set while that's still loading, so starting before it resolves
 * would auto-play tours for users who already finished them. Guarded with a ref
 * (not just the dependency array) so an unrelated profile refetch later in the
 * page's life can't reset an in-progress tour back to step 1.
 */
export const useAutoStartTour = (tourId: TourId, ready: boolean) => {
  const { completedTours, isProfileLoading, startTour } = useOnboarding();
  const hasAutoStarted = useRef(false);

  useEffect(() => {
    if (hasAutoStarted.current || !ready || isProfileLoading || completedTours.has(tourId)) return;
    hasAutoStarted.current = true;
    startTour(tourId);
  }, [ready, isProfileLoading, completedTours, startTour, tourId]);
};

/**
 * `useAutoStartTour` needs `OnboardingProvider` above it in the component tree.
 * The provider lives inside `DashboardLayout`, so calling the hook directly in a
 * page component's top-level body doesn't work — that body runs while building
 * the `children` DashboardLayout is *given*, which makes the page an ancestor of
 * the provider, not a descendant. Render this instead, nested inside
 * `<DashboardLayout>`, where it truly sits under the provider.
 */
export const AutoStartTour = ({ tourId, ready }: { tourId: TourId; ready: boolean }) => {
  useAutoStartTour(tourId, ready);
  return null;
};
