import { useEffect, useMemo, useState } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { toast } from 'sonner';
import DashboardLayout from '@/components/layout/DashboardLayout';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog';
import { Skeleton } from '@/components/ui/skeleton';
import { ClosedLoadRow, LoadCard } from '@/components/transport/LoadCard';
import { LoadEditor, type EditorMode } from '@/components/transport/LoadEditor';
import { RouteLine } from '@/components/transport/RouteLine';
import { isSessionExpiredError } from '@/contexts/AuthContext';
import { useCloseTransportLoad, useDeleteTransportLoad, useTransportLoads } from '@/hooks/useDashboard';
import { carsText, loadStatus, loadTitle, todayIso, usedCities, type TransportLoad } from '@/lib/transportLoads';

type View = 'active' | 'closed';

const NEW_LOAD = { to: { search: '?new=1' }, state: { fromList: true } };

function EmptyLoads() {
  const { t } = useTranslation();
  return (
    <div className="card p-5 sm:p-6">
      <h2 className="text-[1.5rem]">{t('transport.emptyTitle')}</h2>
      <p className="mt-1.5 max-w-[40rem] text-muted-foreground">{t('transport.emptyText')}</p>
      <figure className="mt-5 max-w-[34rem] rounded-[var(--radius-control)] border border-dashed border-border px-4 pb-4 pt-3">
        <figcaption className="text-sm text-muted-foreground">{t('transport.example')}</figcaption>
        <RouteLine
          className="mt-3 opacity-70"
          from={{ country: 'DE', city: t('transport.exampleFrom') }}
          to={{ country: 'BG', city: t('transport.exampleTo') }}
        />
      </figure>
      <Link {...NEW_LOAD} className="btn btn-primary mt-6">
        <span aria-hidden="true">+</span> {t('transport.newLoad')}
      </Link>
    </div>
  );
}

function ListSkeleton() {
  return (
    <div className="mt-8 space-y-4" aria-hidden="true">
      <Skeleton className="h-11 w-64" />
      <Skeleton className="h-56 w-full rounded-[var(--radius-card)]" />
      <Skeleton className="h-56 w-full rounded-[var(--radius-card)]" />
    </div>
  );
}

/** Active and closed loads side by side as a two-way switch, each with its count. */
function ViewSwitch({ view, onChange, counts }: { view: View; onChange: (view: View) => void; counts: Record<View, number> }) {
  const { t } = useTranslation();
  const options: { value: View; label: string }[] = [
    { value: 'active', label: t('transport.activeTab') },
    { value: 'closed', label: t('transport.closedTab') },
  ];
  return (
    <div role="group" aria-label={t('transport.viewsLabel')} className="segmented">
      {options.map((option) => (
        <button key={option.value} type="button" aria-pressed={view === option.value} onClick={() => onChange(option.value)}>
          {option.label}
          <span className="segmented-count">{counts[option.value]}</span>
        </button>
      ))}
    </div>
  );
}

/** Which panel the address asks for: ?new=1, ?edit=:id (an expired load gets new days), ?copy=:id. */
function sheetFor(
  params: URLSearchParams,
  loads: readonly TransportLoad[],
  today: string,
): { mode: EditorMode; load?: TransportLoad } | null {
  if (params.get('new') !== null) return { mode: 'new' };
  const find = (id: string | null) => (id === null ? undefined : loads.find((load) => String(load.id) === id));
  const edited = find(params.get('edit'));
  if (edited) {
    // A closed load can't be edited: the nearest useful thing is a new one like it.
    if (!edited.open) return { mode: 'copy', load: edited };
    return { mode: loadStatus(edited, today) === 'expired' ? 'renew' : 'edit', load: edited };
  }
  const copied = find(params.get('copy'));
  return copied ? { mode: 'copy', load: copied } : null;
}

/**
 * Превоз на коли: the dealer's loads ("заявки"), laid out like the carrier app's trips. The editor
 * opens over the list as a panel named in the address, so the list stays where it was underneath,
 * Back closes the panel, and a saved load glows in place when it does.
 */
export default function Transport() {
  const { t } = useTranslation();
  const loads = useTransportLoads();
  const closeLoad = useCloseTransportLoad();
  const deleteLoad = useDeleteTransportLoad();
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const location = useLocation();
  const today = todayIso();
  const [view, setView] = useState<View>('active');
  const [highlight, setHighlight] = useState<{ id: number; token: number } | null>(null);
  const [confirm, setConfirm] = useState<{ kind: 'found' | 'delete'; load: TransportLoad } | null>(null);

  const all = useMemo(() => loads.data ?? [], [loads.data]);
  const { active, closed } = useMemo(() => {
    const live = all.filter((load) => loadStatus(load, today) === 'open');
    const expired = all.filter((load) => loadStatus(load, today) === 'expired');
    return {
      // The loads carriers see, soonest pickup first; then those whose days ran out.
      active: [
        ...live.sort((a, b) => a.pickupFrom.localeCompare(b.pickupFrom) || a.id - b.id),
        ...expired.sort((a, b) => b.pickupTo.localeCompare(a.pickupTo)),
      ],
      closed: all.filter((load) => !load.open).sort((a, b) => (b.closedAt ?? '').localeCompare(a.closedAt ?? '')),
    };
  }, [all, today]);
  const cities = useMemo(() => usedCities(all), [all]);

  const sheet = loads.isSuccess ? sheetFor(params, all, today) : null;
  const asksForLoad = params.get('edit') !== null || params.get('copy') !== null;
  const sheetMissing = loads.isSuccess && asksForLoad && sheet === null;

  // A link to a load that is gone (deleted, or never this dealer's): say so and drop it.
  useEffect(() => {
    if (!sheetMissing) return;
    toast.error(t('transport.loadGone'));
    setParams({}, { replace: true });
  }, [sheetMissing, setParams, t]);

  const closeSheet = () => {
    if ((location.state as { fromList?: boolean } | null)?.fromList) navigate(-1);
    else setParams({}, { replace: true });
  };

  const onSaved = (id: number) => {
    setHighlight({ id, token: Date.now() });
    setView('active');
    closeSheet();
  };

  const confirmAction = () => {
    if (!confirm) return;
    const { kind, load } = confirm;
    const handlers = {
      onSuccess: () => {
        setConfirm(null);
        toast.success(t(kind === 'found' ? 'transport.foundDone' : 'transport.deleted'));
      },
      onError: (err: Error) => {
        setConfirm(null);
        if (!isSessionExpiredError(err)) toast.error(t('transport.actionFailed'));
      },
    };
    if (kind === 'found') closeLoad.mutate(load.id, handlers);
    else deleteLoad.mutate(load.id, handlers);
  };
  const confirmBusy = closeLoad.isPending || deleteLoad.isPending;

  return (
    <DashboardLayout>
      <div className="page-enter mx-auto max-w-7xl">
        <header className="flex flex-wrap items-end justify-between gap-x-8 gap-y-5">
          <div className="max-w-[36rem]">
            <p className="text-sm text-muted-foreground">{t('transport.eyebrow')}</p>
            <h1 className="page-title mt-1">{t('transport.title')}</h1>
            <p className="mt-2 text-[0.9375rem] leading-relaxed text-muted-foreground">{t('transport.intro')}</p>
          </div>
          <Link {...NEW_LOAD} className="btn btn-primary w-full sm:w-auto">
            <span aria-hidden="true">+</span> {t('transport.newLoad')}
          </Link>
        </header>

        {loads.isPending ? (
          <ListSkeleton />
        ) : loads.isError ? (
          <div className="card mt-8 flex flex-wrap items-center justify-between gap-4 p-5">
            <p className="font-medium">{t('transport.loadFailed')}</p>
            <button type="button" className="btn-small" onClick={() => void loads.refetch()}>
              {t('transport.retry')}
            </button>
          </div>
        ) : (
          <>
            <div className="mt-8">
              <ViewSwitch view={view} onChange={setView} counts={{ active: active.length, closed: closed.length }} />
            </div>
            <div className="mt-4">
              {view === 'active' ? (
                active.length === 0 ? (
                  <EmptyLoads />
                ) : (
                  <ul className="space-y-4">
                    {active.map((load) => (
                      <li key={load.id}>
                        <LoadCard
                          load={load}
                          today={today}
                          highlight={highlight?.id === load.id ? highlight.token : undefined}
                          onFound={() => setConfirm({ kind: 'found', load })}
                          onDelete={() => setConfirm({ kind: 'delete', load })}
                        />
                      </li>
                    ))}
                  </ul>
                )
              ) : closed.length === 0 ? (
                <p className="card p-5 text-muted-foreground">{t('transport.closedEmpty')}</p>
              ) : (
                <ul className="space-y-3">
                  {closed.map((load) => (
                    <li key={load.id}>
                      <ClosedLoadRow load={load} onDelete={() => setConfirm({ kind: 'delete', load })} />
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </>
        )}
      </div>

      {sheet && (
        <LoadEditor
          key={`${sheet.mode}-${sheet.load?.id ?? 'new'}`}
          mode={sheet.mode}
          load={sheet.load}
          cities={cities}
          today={today}
          onClose={closeSheet}
          onSaved={onSaved}
        />
      )}

      <AlertDialog open={confirm !== null} onOpenChange={(open) => !open && !confirmBusy && setConfirm(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t(confirm?.kind === 'found' ? 'transport.foundTitle' : 'transport.deleteTitle')}</AlertDialogTitle>
            <AlertDialogDescription asChild>
              <div>
                {confirm && (
                  <>
                    <p className="font-medium text-foreground">
                      {loadTitle(confirm.load)} · {carsText(confirm.load.cars)}
                    </p>
                    <p className="mt-2">{t(confirm.kind === 'found' ? 'transport.foundText' : 'transport.deleteText')}</p>
                  </>
                )}
              </div>
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={confirmBusy}>{t('transport.cancel')}</AlertDialogCancel>
            <AlertDialogAction
              disabled={confirmBusy}
              onClick={(event) => {
                // Stay open until the API answers, so the outcome is seen in place.
                event.preventDefault();
                confirmAction();
              }}
              className={confirm?.kind === 'delete' ? 'bg-destructive text-destructive-foreground hover:bg-destructive/90' : undefined}
            >
              {t(confirm?.kind === 'found' ? 'transport.foundConfirm' : 'transport.deleteConfirm')}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </DashboardLayout>
  );
}
