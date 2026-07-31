import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useUpdateImportedOfferPurchasePrice } from '@/hooks/useDashboard';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  DialogFooter,
} from '@/components/ui/dialog';
import { toast } from 'sonner';

interface PurchasePriceDialogProps {
  offerId: number | null;
  initialValue: number | null;
  onClose: () => void;
}

const PurchasePriceDialog = ({ offerId, initialValue, onClose }: PurchasePriceDialogProps) => {
  const { t } = useTranslation();
  const [value, setValue] = useState('');
  const mutation = useUpdateImportedOfferPurchasePrice();

  useEffect(() => {
    if (offerId != null) {
      setValue(initialValue != null ? String(initialValue) : '');
    }
  }, [offerId, initialValue]);

  const handleSave = async () => {
    const trimmed = value.trim();
    const parsed = trimmed ? parseInt(trimmed, 10) : null;
    if (trimmed && (isNaN(parsed as number) || (parsed as number) < 0)) {
      toast.error(`${t('garage.purchasePrice')} е невалидна`);
      return;
    }
    if (offerId == null) return;
    try {
      await mutation.mutateAsync({ id: offerId, purchasePrice: parsed });
      toast.success(t('garage.updatedSuccess'));
      onClose();
    } catch (err) {
      if (isSessionExpiredError(err)) return;
      toast.error((err as Error).message || t('garage.failedToSave'));
    }
  };

  return (
    <Dialog open={offerId != null} onOpenChange={o => !o && onClose()}>
      <DialogContent className="max-w-sm">
        <DialogHeader>
          <DialogTitle className="text-lg font-bold">{t('garage.purchasePrice')}</DialogTitle>
        </DialogHeader>

        <div className="space-y-2 py-1">
          <Label className="text-xs font-medium text-muted-foreground uppercase tracking-wide">
            {`${t('garage.purchasePrice')} (€)`}
          </Label>
          <Input
            type="number"
            min={0}
            autoFocus
            value={value}
            onChange={e => setValue(e.target.value)}
            placeholder="20000"
            onKeyDown={e => { if (e.key === 'Enter') handleSave(); }}
          />
          <p className="text-xs text-muted-foreground">{t('garage.purchasePriceHelp')}</p>
        </div>

        <DialogFooter className="gap-2">
          <Button variant="outline" onClick={onClose} disabled={mutation.isPending}>
            {t('garage.cancel')}
          </Button>
          <Button onClick={handleSave} disabled={mutation.isPending} className="min-w-20">
            {mutation.isPending ? t('garage.saving') : t('garage.save')}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
};

export default PurchasePriceDialog;
