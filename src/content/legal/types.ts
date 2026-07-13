/**
 * Structure of a legal document (Terms, Privacy Policy).
 *
 * Blanks that only a lawyer or the company can fill are written as `{{TODO: ...}}` inside the
 * text. LegalDocumentPage renders those markers highlighted, so an unfinished document is
 * impossible to miss in review — and `isDraft` puts a banner at the top of the page.
 */
export interface LegalSection {
  heading: string;
  /** Paragraphs. A paragraph starting with '- ' is rendered as a list item. */
  body: string[];
}

export interface LegalDocument {
  title: string;
  /** Must match TERMS_VERSION in src/lib/legal.ts for the Terms document. */
  version: string;
  effectiveDate: string;
  /** True until the text has been reviewed and approved by a lawyer. */
  isDraft: boolean;
  intro: string[];
  sections: LegalSection[];
}

export type LegalDocumentByLanguage = Record<'bg' | 'en', LegalDocument>;
