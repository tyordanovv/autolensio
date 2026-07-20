export type TourId = 'dashboard' | 'search' | 'garage';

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
      { target: 'dashboard-search', titleKey: 'onboarding.dashboard.step1Title', bodyKey: 'onboarding.dashboard.step1Body', placement: 'bottom' },
      { target: 'dashboard-stats', titleKey: 'onboarding.dashboard.step2Title', bodyKey: 'onboarding.dashboard.step2Body', placement: 'bottom' },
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
