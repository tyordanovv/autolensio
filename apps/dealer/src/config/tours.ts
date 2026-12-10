export type TourId = 'dashboard' | 'search' | 'garageImport' | 'garage';

export interface TourStepConfig {
  /** Matches a `data-tour="<target>"` attribute on the element this step points at. */
  target: string;
  titleKey: string;
  bodyKey: string;
  placement?: 'top' | 'bottom' | 'left' | 'right';
}

export interface TourConfig {
  id: TourId;
  /** The route this tour auto-starts on; all its steps live on that one page. */
  route: string;
  steps: TourStepConfig[];
}

export const TOURS: TourConfig[] = [
  {
    id: 'dashboard',
    route: '/',
    steps: [
      // In page order, top to bottom: the summary, then the search that heads the list, then the list.
      { target: 'dashboard-stats', titleKey: 'onboarding.dashboard.step2Title', bodyKey: 'onboarding.dashboard.step2Body', placement: 'bottom' },
      { target: 'dashboard-search', titleKey: 'onboarding.dashboard.step1Title', bodyKey: 'onboarding.dashboard.step1Body', placement: 'bottom' },
      { target: 'dashboard-sold-table', titleKey: 'onboarding.dashboard.step3Title', bodyKey: 'onboarding.dashboard.step3Body', placement: 'top' },
    ],
  },
  {
    id: 'search',
    route: '/analytics',
    steps: [
      { target: 'search-picker', titleKey: 'onboarding.search.step1Title', bodyKey: 'onboarding.search.step1Body', placement: 'bottom' },
      { target: 'search-cta', titleKey: 'onboarding.search.step2Title', bodyKey: 'onboarding.search.step2Body', placement: 'top' },
    ],
  },
  // Separate tour + completion key from 'garage' on purpose: 'garage' predates
  // the mobile.bg import feature, so dealers who already finished it have
  // 'garage' recorded as complete and would never see a step bolted onto it.
  // A distinct id means this auto-starts for every dealer independently of
  // whether they've already been through the rest of the garage tour.
  {
    id: 'garageImport',
    route: '/garage',
    steps: [
      { target: 'garage-import-button', titleKey: 'onboarding.garageImport.step1Title', bodyKey: 'onboarding.garageImport.step1Body', placement: 'bottom' },
    ],
  },
  {
    id: 'garage',
    route: '/garage',
    steps: [
      { target: 'garage-add-button', titleKey: 'onboarding.garage.step1Title', bodyKey: 'onboarding.garage.step1Body', placement: 'bottom' },
      { target: 'garage-cars', titleKey: 'onboarding.garage.step2Title', bodyKey: 'onboarding.garage.step2Body', placement: 'top' },
    ],
  },
];

export const findTour = (id: TourId) => TOURS.find(tour => tour.id === id);

// Finishing one tour leads straight into the next, so onboarding reads as one
// continuous walk through the app — dashboard, then search, then garage import,
// then garage — rather than four disconnected pop-ups the user has to go find
// separately. garageImport and garage share a route ('/garage'); chaining
// between them navigates to the same path with new router state, which the
// provider's location.state effect still picks up without needing a remount.
const TOUR_ORDER: TourId[] = ['dashboard', 'search', 'garageImport', 'garage'];

export const nextTourId = (id: TourId): TourId | null => {
  const index = TOUR_ORDER.indexOf(id);
  return index >= 0 && index < TOUR_ORDER.length - 1 ? TOUR_ORDER[index + 1] : null;
};
