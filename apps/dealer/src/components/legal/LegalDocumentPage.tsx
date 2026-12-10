import { Fragment } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { ArrowLeft, AlertTriangle } from 'lucide-react';
import { LegalDocument, LegalDocumentByLanguage } from '@/content/legal/types';

const TODO_PATTERN = /(\{\{TODO:[^}]*\}\})/g;

/** Renders {{TODO: ...}} markers as visible highlights so an unfinished document is obvious. */
const Paragraph = ({ text }: { text: string }) => (
  <>
    {text.split(TODO_PATTERN).map((part, i) =>
      part.startsWith('{{TODO:') ? (
        <mark
          key={i}
          className="rounded bg-yellow-400/20 px-1.5 py-0.5 text-yellow-700 dark:text-yellow-400 font-medium"
        >
          {part.replace(/^\{\{TODO:\s*/, '').replace(/\}\}$/, '')}
        </mark>
      ) : (
        <Fragment key={i}>{part}</Fragment>
      ),
    )}
  </>
);

const Body = ({ body }: { body: string[] }) => {
  const blocks: React.ReactNode[] = [];
  let list: string[] = [];

  const flushList = (key: string) => {
    if (list.length === 0) return;
    blocks.push(
      <ul key={key} className="list-disc pl-5 space-y-1.5 text-muted-foreground">
        {list.map((item, i) => (
          <li key={i}>
            <Paragraph text={item} />
          </li>
        ))}
      </ul>,
    );
    list = [];
  };

  body.forEach((line, i) => {
    if (line.startsWith('- ')) {
      list.push(line.slice(2));
      return;
    }
    flushList(`list-${i}`);
    blocks.push(
      <p key={i} className="text-muted-foreground leading-relaxed">
        <Paragraph text={line} />
      </p>,
    );
  });
  flushList('list-end');

  return <div className="space-y-3">{blocks}</div>;
};

const LegalDocumentPage = ({ document }: { document: LegalDocumentByLanguage }) => {
  const { t, i18n } = useTranslation();
  const language = (i18n.language.startsWith('en') ? 'en' : 'bg') as keyof LegalDocumentByLanguage;
  const doc: LegalDocument = document[language];

  return (
    <div className="min-h-screen bg-background">
      <div className="max-w-3xl mx-auto px-4 sm:px-6 py-10">
        <Link
          to="/login"
          className="inline-flex items-center gap-2 text-sm text-muted-foreground hover:text-foreground transition-colors mb-8"
        >
          <ArrowLeft className="w-4 h-4" />
          {t('legal.back')}
        </Link>

        <h1 className="text-3xl font-bold text-foreground">{doc.title}</h1>
        <p className="text-sm text-muted-foreground mt-2">
          {t('legal.versionLine', { version: doc.version, date: doc.effectiveDate })}
        </p>

        {doc.isDraft && (
          <div className="flex items-start gap-3 p-4 rounded-lg bg-yellow-400/10 border border-yellow-400/30 mt-6">
            <AlertTriangle className="w-5 h-5 flex-shrink-0 mt-0.5 text-yellow-600 dark:text-yellow-400" />
            <div className="text-sm text-foreground">
              <div className="font-semibold">{t('legal.draftTitle')}</div>
              <p className="text-muted-foreground mt-1">{t('legal.draftText')}</p>
            </div>
          </div>
        )}

        <div className="mt-8 space-y-3">
          {doc.intro.map((line, i) => (
            <p key={i} className="text-muted-foreground leading-relaxed">
              <Paragraph text={line} />
            </p>
          ))}
        </div>

        <div className="mt-10 space-y-8">
          {doc.sections.map((section) => (
            <section key={section.heading}>
              <h2 className="text-lg font-semibold text-foreground mb-3">{section.heading}</h2>
              <Body body={section.body} />
            </section>
          ))}
        </div>
      </div>
    </div>
  );
};

export default LegalDocumentPage;
