import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useUserProfile, useCompleteOnboardingTour } from '@/hooks/useDashboard';
import { TourId, findTour, nextTourId } from '@/config/tours';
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
  const navigate = useNavigate();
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

  const closeTour = useCallback(() => {
    setActiveTourId(null);
    setActiveStepIndex(0);
  }, []);

  // Skipping still records the tour as done — an onboarding popup that reappears
  // every time you dismiss it is a much worse experience than one that stays gone.
  // Unlike finishing the last step, skipping does NOT chain into the next tour —
  // the user just said they don't want this one, so immediately opening another
  // would be pushy, not helpful.
  const skip = useCallback(() => {
    if (activeTourId) {
      completeTour.mutate(activeTourId);
    }
    closeTour();
  }, [activeTourId, completeTour, closeTour]);

  const next = useCallback(() => {
    if (!activeTourId) return;
    const tour = findTour(activeTourId);
    if (!tour) return;

    if (activeStepIndex + 1 < tour.steps.length) {
      setActiveStepIndex(i => i + 1);
      return;
    }

    // Last step: mark this tour done, then lead straight into the next one in
    // sequence (dashboard -> search -> garage) so a first-time user gets one
    // continuous walk across the app instead of three separate pop-ups they'd
    // have to stumble into on their own. Skips that — via the replay menu — if
    // the next tour is already completed, since re-forcing a finished tour on
    // someone who's just replaying one out of curiosity would be annoying.
    completeTour.mutate(activeTourId);
    const upcomingId = nextTourId(activeTourId);
    const upcomingTour = upcomingId && !completedTours.has(upcomingId) ? findTour(upcomingId) : undefined;
    if (upcomingTour) {
      navigate(upcomingTour.route, { state: { startTour: upcomingTour.id }, replace: true });
      return;
    }
    closeTour();
  }, [activeTourId, activeStepIndex, completeTour, completedTours, navigate, closeTour]);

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
    skip,
  }), [activeTourId, activeStepIndex, completedTours, isProfileLoading, startTour, next, prev, skip]);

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
