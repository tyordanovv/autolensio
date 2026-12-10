import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { useTranslation } from 'react-i18next';
import { SITE_URL } from '@/lib/site';
import { otherLanguageName, toggleLanguage } from '@/lib/language';
import { TERMS_PATH, PRIVACY_PATH } from '@/lib/legal';

/**
 * Under every signed-out card: the way back to the marketing site, the legal pages and the
 * language switch. It replaced a "secure authentication" line that told the visitor nothing and
 * left the sign-in pages a dead end for anyone who arrived there by mistake.
 */
const AuthFooter = () => {
  const { t, i18n } = useTranslation();
  const link = 'transition-colors hover:text-foreground focus-visible:outline-none focus-visible:underline';
  return (
    <nav
      aria-label={t('login.footerNav')}
      className="mt-6 flex flex-wrap items-center justify-center gap-x-5 gap-y-2 text-sm text-muted-foreground"
    >
      <a href={SITE_URL} className={`inline-flex items-center gap-1 ${link}`}>
        <ArrowLeft className="h-3.5 w-3.5" aria-hidden />
        autolensio.com
      </a>
      <Link to={TERMS_PATH} className={link}>{t('footer.terms')}</Link>
      <Link to={PRIVACY_PATH} className={link}>{t('footer.privacy')}</Link>
      <button type="button" onClick={() => toggleLanguage(i18n)} className={link}>
        {otherLanguageName(i18n)}
      </button>
    </nav>
  );
};

export default AuthFooter;
