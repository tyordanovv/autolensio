import { useEffect, useRef, useState } from 'react';
import * as PopoverPrimitive from '@radix-ui/react-popover';
import { X } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { Button } from '@/components/ui/button';
import { useOnboarding } from '@/contexts/OnboardingContext';
import { findTour, nextTourId } from '@/config/tours';

// A single element gets `position: relative` + an elevated z-index (so its own
// box-shadow correctly paints over sibling content regardless of DOM order) and
// one combined box-shadow: a crisp ring right at its edge, then a spread big
// enough to cover the entire viewport as a dim "spotlight" backdrop. No overlay
// DOM node needed, so nothing blocks pointer events — the rest of the page stays
// fully clickable while a tour is open.
const HIGHLIGHT_CLASSES = ['relative', 'z-40', 'rounded-lg'];
// 0.6 barely reads on this app's dark theme, whose card surfaces are already
// close to black — there isn't much headroom left to darken further. 0.82 gives
// a clearly visible dim in both themes without fully blacking out dark-mode text.
const SPOTLIGHT_SHADOW = '0 0 0 3px hsl(var(--ring)), 0 0 0 9999px rgb(0 0 0 / 0.82)';

// The one place this app reaches for a real DOM node outside React's tree — the
// element a tour step points at is owned by a distant, unrelated component, so
// there's no prop to thread an "isHighlighted" flag through.
const TourStep = () => {
  const { t } = useTranslation();
  const { activeTourId, activeStepIndex, completedTours, next, prev, skip } = useOnboarding();
  const [targetEl, setTargetEl] = useState<HTMLElement | null>(null);
  const anchorRef = useRef<HTMLElement | null>(null);

  const tour = activeTourId ? findTour(activeTourId) : undefined;
  const step = tour?.steps[activeStepIndex];

  useEffect(() => {
    if (!step) {
      setTargetEl(null);
      return;
    }
    const el = document.querySelector<HTMLElement>(`[data-tour="${step.target}"]`);
    setTargetEl(el);
    if (!el) return;

    el.scrollIntoView?.({ behavior: 'smooth', block: 'center' });
    el.classList.add(...HIGHLIGHT_CLASSES);
    el.style.boxShadow = SPOTLIGHT_SHADOW;
    el.style.transition = 'box-shadow 200ms ease';
    return () => {
      el.classList.remove(...HIGHLIGHT_CLASSES);
      el.style.boxShadow = '';
      el.style.transition = '';
    };
  }, [step]);

  anchorRef.current = targetEl;

  if (!tour || !step || !targetEl) return null;

  const isFirst = activeStepIndex === 0;
  const isLast = activeStepIndex === tour.steps.length - 1;

  const upcomingId = isLast ? nextTourId(tour.id) : null;
  const upcomingPending = upcomingId != null && !completedTours.has(upcomingId);
  const nextLabel = !isLast
    ? t('onboarding.controls.next')
    : upcomingPending
      ? t('onboarding.controls.continueTo', { name: t(`onboarding.pageNames.${upcomingId}`) })
      : t('onboarding.controls.finish');

  return (
    <PopoverPrimitive.Root open>
      <PopoverPrimitive.Anchor virtualRef={anchorRef} />
      <PopoverPrimitive.Portal>
        <PopoverPrimitive.Content
          side={step.placement ?? 'bottom'}
          sideOffset={12}
          collisionPadding={16}
          onEscapeKeyDown={skip}
          onInteractOutside={e => e.preventDefault()}
          className="z-50 w-[calc(100vw-2rem)] sm:w-80 rounded-lg border border-border bg-popover p-4 text-popover-foreground shadow-lg outline-none animate-fade-in"
        >
          <div className="flex items-start justify-between gap-3 mb-1.5">
            <p className="font-semibold text-sm text-foreground">{t(step.titleKey)}</p>
            <button
              onClick={skip}
              aria-label={t('onboarding.controls.skip')}
              className="text-muted-foreground hover:text-foreground shrink-0 -mt-0.5 -mr-0.5"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
          <p className="text-sm text-muted-foreground leading-relaxed mb-4">{t(step.bodyKey)}</p>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs text-muted-foreground shrink-0">
              {t('onboarding.controls.stepCounter', { current: activeStepIndex + 1, total: tour.steps.length })}
            </span>
            <div className="flex gap-2 ml-auto">
              {!isFirst && (
                <Button variant="outline" size="sm" onClick={prev} className="h-7 px-2.5 text-xs">
                  {t('onboarding.controls.back')}
                </Button>
              )}
              <Button size="sm" onClick={next} className="h-7 px-2.5 text-xs">
                {nextLabel}
              </Button>
            </div>
          </div>
        </PopoverPrimitive.Content>
      </PopoverPrimitive.Portal>
    </PopoverPrimitive.Root>
  );
};

export default TourStep;
