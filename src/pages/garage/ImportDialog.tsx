import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useQueryClient } from '@tanstack/react-query';
import { useStartImport, useImportStatus } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Progress } from '@/components/ui/progress';
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogFooter,
} from '@/components/ui/dialog';
import { Loader2, CheckCircle2, XCircle } from 'lucide-react';
import { toast } from 'sonner';
import { normalizeStorefrontUrl } from '@/lib/storefront';

interface ImportDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

type Step = 'form' | 'status';

const ImportDialog = ({ open, onOpenChange }: ImportDialogProps) => {
  const { t } = useTranslation();
  const queryClient = useQueryClient();
  const [step, setStep] = useState<Step>('form');
  const [url, setUrl] = useState('');
  const [urlError, setUrlError] = useState('');

  const startMutation = useStartImport();
  const statusQuery = useImportStatus(step === 'status');
  const status = statusQuery.data;

  const resetAndClose = () => {
    setStep('form');
    setUrl('');
    setUrlError('');
    onOpenChange(false);
  };

  const handleSubmit = async () => {
    const storefront = normalizeStorefrontUrl(url);
    if (!storefront) {
      setUrlError(t('garage.importUrlInvalid'));
      return;
    }
    setUrlError('');
    try {
      const result = await startMutation.mutateAsync(storefront);
      if (!result.ok) {
        toast.info(t('garage.importAlreadyRunning'));
      }
      setStep('status');
    } catch (err) {
      if (isSessionExpiredError(err)) return;
      toast.error((err as Error).message || t('garage.importStartFailed'));
    }
  };

  const handleDone = () => {
    queryClient.invalidateQueries({ queryKey: ['dealerImports'] });
    queryClient.invalidateQueries({ queryKey: ['garageBenchmarks'] });
    toast.success(t('garage.importDoneToast'));
    resetAndClose();
  };

  const handleTryAgain = () => {
    setStep('form');
  };

  const renderBody = () => {
    if (step === 'form') {
      return (
        <div className="space-y-3 py-1">
          <Label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">
            {t('garage.importUrlLabel')}
          </Label>
          <Input
            value={url}
            onChange={e => { setUrl(e.target.value); setUrlError(''); }}
            placeholder={t('garage.importUrlPlaceholder')}
            onKeyDown={e => { if (e.key === 'Enter') handleSubmit(); }}
          />
          <p className="text-xs text-muted-foreground">{t('garage.importUrlHelp')}</p>
          {urlError && <p className="text-xs text-destructive">{urlError}</p>}
        </div>
      );
    }

    // step === 'status'
    if (!status || status.status === 'NONE' || status.status === 'SCANNING' || status.status === 'IMPORTING') {
      const total = status?.totalListings ?? 0;
      const done = (status?.alreadyKnown ?? 0) + (status?.created ?? 0);
      const determinate = total > 0;
      const label = status?.status === 'IMPORTING'
        ? t('garage.importProgressImporting')
        : t('garage.importProgressScanning');

      return (
        <div className="space-y-3 py-1">
          <div className="flex items-center gap-2 text-sm text-foreground">
            <Loader2 className="h-4 w-4 animate-spin text-primary" />
            {label}
          </div>
          {determinate ? (
            <Progress value={Math.min(100, Math.round((done / total) * 100))} />
          ) : (
            <div className="h-4 w-full overflow-hidden rounded-full bg-secondary">
              <div className="h-full w-1/3 rounded-full bg-primary animate-pulse" />
            </div>
          )}
          {determinate && (
            <p className="text-xs text-muted-foreground">
              {t('garage.importProgressCount', { done, total })}
            </p>
          )}
        </div>
      );
    }

    if (status.status === 'COMPLETED') {
      return (
        <div className="space-y-3 py-1">
          <div className="flex items-center gap-2 text-sm font-medium text-foreground">
            <CheckCircle2 className="h-5 w-5 text-green-500" />
            {t('garage.importCompleteTitle')}
          </div>
          <p className="text-sm text-foreground">
            {t('garage.importSummary', {
              total: status.totalListings,
              created: status.created,
              alreadyKnown: status.alreadyKnown,
              unmatched: status.unmatched,
              failed: status.failed,
              delisted: status.delisted,
            })}
          </p>
          {status.unmatched > 0 && (
            <p className="text-xs text-muted-foreground">
              {t('garage.importUnmatchedExplain', { count: status.unmatched })}
            </p>
          )}
          {status.failed > 0 && (
            <p className="text-xs text-muted-foreground">
              {t('garage.importFailedExplain', { count: status.failed })}
            </p>
          )}
          {status.reserved > 0 && (
            <p className="text-xs text-muted-foreground">
              {t('garage.importReservedExplain', { count: status.reserved })}
            </p>
          )}
          {status.incompleteScan && (
            <p className="text-xs text-muted-foreground">
              {t('garage.importIncompleteScanExplain')}
            </p>
          )}
        </div>
      );
    }

    // FAILED
    return (
      <div className="space-y-3 py-1">
        <div className="flex items-center gap-2 text-sm font-medium text-destructive">
          <XCircle className="h-5 w-5" />
          {t('garage.importFailedTitle')}
        </div>
        <p className="text-sm text-muted-foreground">
          {status.error || t('garage.importUnknownError')}
        </p>
      </div>
    );
  };

  const renderFooter = () => {
    if (step === 'form') {
      return (
        <DialogFooter className="gap-2">
          <Button variant="outline" onClick={resetAndClose} disabled={startMutation.isPending}>
            {t('garage.cancel')}
          </Button>
          <Button onClick={handleSubmit} disabled={startMutation.isPending} className="min-w-24">
            {startMutation.isPending ? t('garage.importStarting') : t('garage.importSubmit')}
          </Button>
        </DialogFooter>
      );
    }

    if (status?.status === 'COMPLETED') {
      return (
        <DialogFooter>
          <Button onClick={handleDone} className="min-w-20">{t('garage.importDone')}</Button>
        </DialogFooter>
      );
    }

    if (status?.status === 'FAILED') {
      return (
        <DialogFooter className="gap-2">
          <Button variant="outline" onClick={resetAndClose}>{t('garage.cancel')}</Button>
          <Button onClick={handleTryAgain}>{t('garage.importTryAgain')}</Button>
        </DialogFooter>
      );
    }

    return null;
  };

  return (
    <Dialog open={open} onOpenChange={o => !o && resetAndClose()}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle className="text-lg font-bold">{t('garage.importDialogTitle')}</DialogTitle>
        </DialogHeader>
        {renderBody()}
        {renderFooter()}
      </DialogContent>
    </Dialog>
  );
};

export default ImportDialog;
