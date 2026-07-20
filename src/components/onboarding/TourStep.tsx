import { useEffect, useRef, useState } from 'react';
import * as PopoverPrimitive from '@radix-ui/react-popover';
import { X } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { Button } from '@/components/ui/button';
import { useOnboarding } from '@/contexts/OnboardingContext';
import { findTour } from '@/config/tours';

const HIGHLIGHT_CLASSES = ['ring-2', 'ring-primary', 'ring-offset-2', 'ring-offset-background', 'rounded-lg'];

// The one place this app reaches for a real DOM node outside React's tree — the
// element a tour step points at is owned by a distant, unrelated component, so
// there's no prop to thread an "isHighlighted" flag through.
const TourStep = () => {
  const { t } = useTranslation();
  const { activeTourId, activeStepIndex, next, prev, skip } = useOnboarding();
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
    return () => {
      el.classList.remove(...HIGHLIGHT_CLASSES);
    };
  }, [step]);

  anchorRef.current = targetEl;

  if (!tour || !step || !targetEl) return null;

  const isFirst = activeStepIndex === 0;
  const isLast = activeStepIndex === tour.steps.length - 1;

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
          className="z-50 w-80 max-w-[calc(100vw-2rem)] rounded-lg border border-border bg-popover p-4 text-popover-foreground shadow-lg outline-none animate-fade-in"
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
          <div className="flex items-center justify-between gap-3">
            <span className="text-xs text-muted-foreground shrink-0">
              {t('onboarding.controls.stepCounter', { current: activeStepIndex + 1, total: tour.steps.length })}
            </span>
            <div className="flex gap-2">
              {!isFirst && (
                <Button variant="outline" size="sm" onClick={prev} className="h-7 px-2.5 text-xs">
                  {t('onboarding.controls.back')}
                </Button>
              )}
              <Button size="sm" onClick={next} className="h-7 px-2.5 text-xs">
                {isLast ? t('onboarding.controls.finish') : t('onboarding.controls.next')}
              </Button>
            </div>
          </div>
        </PopoverPrimitive.Content>
      </PopoverPrimitive.Portal>
    </PopoverPrimitive.Root>
  );
};

export default TourStep;
