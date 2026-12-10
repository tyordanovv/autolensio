import { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQueryClient } from '@tanstack/react-query';
import { useImportStatus } from '@/hooks/useDashboard';
import { Button } from '@/components/ui/button';
import { Loader2, XCircle, X } from 'lucide-react';

const RECENT_FAILURE_MS = 24 * 60 * 60 * 1000;

interface ImportStatusBannerProps {
  /** The import dialog shows the same progress itself; no need to say it twice. */
  hidden: boolean;
  onRetry: () => void;
}

/**
 * Surfaces an import the dealer didn't start from this page — chiefly the one that starts on
 * email verification when they gave their mobile.bg link at registration. Without it the cars
 * would just appear (or, on failure, silently not appear) with nothing on the page saying why.
 */
const ImportStatusBanner = ({ hidden, onRetry }: ImportStatusBannerProps) => {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const { data: status } = useImportStatus(true);
  const [dismissed, setDismissed] = useState(false);
  const wasActive = useRef(false);

  const active = status?.status === 'SCANNING' || status?.status === 'IMPORTING';

  useEffect(() => {
    if (active) {
      wasActive.current = true;
    } else if (wasActive.current) {
      wasActive.current = false;
      queryClient.invalidateQueries({ queryKey: ['dealerImports'] });
      queryClient.invalidateQueries({ queryKey: ['garageBenchmarks'] });
    }
  }, [active, queryClient]);

  if (hidden || dismissed || !status) return null;

  if (active) {
    const done = status.alreadyKnown + status.created;
    return (
      <div className="flex items-center gap-3 rounded-lg border border-border bg-muted/50 p-3 text-sm text-foreground">
        <Loader2 className="h-4 w-4 animate-spin text-primary flex-shrink-0" />
        <span>
          {t('garage.importBannerRunning')}
          {status.totalListings > 0 && (
            <span className="text-muted-foreground"> — {t('garage.importProgressCount', { done, total: status.totalListings })}</span>
          )}
        </span>
      </div>
    );
  }

  const recentFailure = status.status === 'FAILED' && status.finishedAt != null
    && Date.now() - new Date(status.finishedAt).getTime() < RECENT_FAILURE_MS;
  if (!recentFailure) return null;

  return (
    <div className="flex items-start gap-3 rounded-lg border border-destructive/40 bg-destructive/5 p-3 text-sm">
      <XCircle className="h-4 w-4 text-destructive flex-shrink-0 mt-0.5" />
      <div className="flex-1">
        <p className="font-medium text-foreground">{t('garage.importFailedTitle')}</p>
        <p className="text-muted-foreground">{status.error || t('garage.importUnknownError')}</p>
      </div>
      <Button size="sm" variant="outline" onClick={onRetry}>{t('garage.importTryAgain')}</Button>
      <button
        type="button"
        onClick={() => setDismissed(true)}
        className="text-muted-foreground hover:text-foreground"
        aria-label={t('garage.cancel')}
      >
        <X className="h-4 w-4" />
      </button>
    </div>
  );
};

export default ImportStatusBanner;
