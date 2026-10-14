import { Link } from 'react-router-dom';
import { useUserProfile } from '@/hooks/useDashboard';
import { useTranslation } from 'react-i18next';
import { Badge } from '@/components/ui/badge';
import { TERMS_PATH, PRIVACY_PATH } from '@/lib/legal';

const PLAN_BADGE_VARIANT: Record<string, 'default' | 'secondary' | 'outline'> = {
  PRO: 'default',
  ENTERPRISE: 'default',
  FREE: 'secondary',
};

interface UsageMeterProps {
  label: string;
  used: number | undefined;
  limit: number;
}

const UsageMeter = ({ label, used, limit }: UsageMeterProps) => {
  // The API sends -1 for "no cap" — during the beta every plan reports it. Dividing by that
  // produces a negative percentage, so an uncapped plan gets a count and no bar at all.
  const isUnlimited = limit < 0;
  const hasUsage = used != null;
  const pct = hasUsage && !isUnlimited ? Math.min(100, Math.round((used / limit) * 100)) : null;
  const isNear = pct != null && pct >= 80;
  const isExhausted = pct != null && pct >= 100;

  const readout = isUnlimited
    ? `${used ?? 0}/∞`
    : hasUsage
      ? `${used}/${limit}`
      : `${limit}/mo`;

  return (
    <div className="flex flex-col gap-1 min-w-[90px]">
      <div className="flex justify-between gap-2 text-[10px] text-muted-foreground/70">
        <span>{label}</span>
        <span className={isExhausted ? 'text-destructive' : isNear ? 'text-yellow-500' : ''}>
          {readout}
        </span>
      </div>
      {pct != null && (
        <div className="h-0.5 rounded-full bg-muted overflow-hidden">
          <div
            className={`h-full rounded-full transition-all ${
              isExhausted ? 'bg-destructive' : isNear ? 'bg-yellow-500' : 'bg-primary'
            }`}
            style={{ width: `${pct}%` }}
          />
        </div>
      )}
    </div>
  );
};

export const DashboardFooter = () => {
  const { t } = useTranslation();
  const { data: profile } = useUserProfile();

  // "Models 0/∞ · Queries 0/∞" told nobody anything. Meters only earn a place in the footer
  // once there is a cap to approach; until then the plan lives on the profile page.
  const hasCaps = !!profile && (profile.modelLimitPerMonth >= 0 || profile.queryLimitPerMonth >= 0);

  return (
    <footer className="border-t border-border/40 bg-card/20 px-4 sm:px-6 py-2.5 flex items-center justify-between gap-4 text-xs text-muted-foreground/60">
      {/* Left: plan + usage */}
      {profile && hasCaps ? (
        <div className="flex items-center gap-3 sm:gap-4">
          <Badge
            variant={PLAN_BADGE_VARIANT[profile.planType] ?? 'outline'}
            className="text-[10px] h-4 px-1.5 shrink-0"
          >
            {profile.planType}
          </Badge>
          <div className="hidden sm:flex items-center gap-4">
            <UsageMeter
              label={t('footer.models')}
              used={profile.modelsUsedThisMonth}
              limit={profile.modelLimitPerMonth}
            />
            <UsageMeter
              label={t('footer.queries')}
              used={profile.queriesUsedThisMonth}
              limit={profile.queryLimitPerMonth}
            />
          </div>
        </div>
      ) : (
        <div />
      )}

      {/* Right: legal */}
      <div className="flex items-center gap-2 sm:gap-3 shrink-0 text-[11px]">
        <span className="hidden sm:inline">© 2026 Autolensio</span>
        <span className="hidden sm:inline text-border">·</span>
        <Link to={TERMS_PATH} className="hover:text-foreground transition-colors">{t('footer.terms')}</Link>
        <span className="text-border">·</span>
        <Link to={PRIVACY_PATH} className="hover:text-foreground transition-colors">{t('footer.privacy')}</Link>
        <span className="text-border">·</span>
        <a href="mailto:support@autolensio.com" className="hover:text-foreground transition-colors">{t('footer.contact')}</a>
      </div>
    </footer>
  );
};
