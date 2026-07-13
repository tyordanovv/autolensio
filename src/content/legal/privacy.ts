import { LegalDocument, LegalDocumentByLanguage } from './types';

/**
 * DRAFT — not legal advice and not reviewed by a lawyer.
 *
 * The "what we store" sections describe what this frontend actually does today (JWT and UI
 * preferences in localStorage, the data entered in Garage). Anything the frontend cannot see —
 * server-side retention, sub-processors, analytics/tracking — is left as a `{{TODO: ...}}`
 * marker rather than guessed at. Do not set `isDraft: false` until a lawyer has signed off.
 */

const EFFECTIVE_DATE = '{{TODO: effective date}}';

const bg: LegalDocument = {
  title: 'Политика за поверителност',
  version: '2026-07-13-draft',
  effectiveDate: EFFECTIVE_DATE,
  isDraft: true,
  intro: [
    'Настоящата политика обяснява какви лични данни събираме чрез платформата Autolensio, на какво основание ги обработваме и какви права имате съгласно Общия регламент относно защитата на данните (GDPR).',
  ],
  sections: [
    {
      heading: '1. Администратор на лични данни',
      body: [
        'Администратор е {{TODO: пълно фирмено наименование}}, ЕИК {{TODO: ЕИК}}, адрес {{TODO: адрес}}.',
        '- Контакт по въпроси за защита на данните: {{TODO: имейл за защита на данните}}',
        '- Длъжностно лице по защита на данните (DPO): {{TODO: назначено ли е DPO — не е задължително за всички}}',
      ],
    },
    {
      heading: '2. Какви данни събираме',
      body: [
        'Данни за профила, които предоставяте при регистрация: име и фамилия, електронна поща, телефонен номер, статус на официален дилър, наименование и град на автокъщата (когато е приложимо).',
        'Данни, които въвеждате в Услугата: информация за автомобили в раздел „Гараж“ (марка, модел, година, пробег, цена, статус на продажба и др.), както и запазени аналитични конфигурации.',
        'Данни за използването: заявки към аналитичните модули и месечна консумация спрямо лимитите на плана.',
        'Технически данни: {{TODO: какви логове съхранява сървърът — IP адрес, тип браузър, време на заявката}}',
      ],
    },
    {
      heading: '3. Цели и правни основания',
      body: [
        '- Създаване и поддържане на профил и предоставяне на Услугата — чл. 6, ал. 1, б. „б“ GDPR (изпълнение на договор).',
        '- Потвърждаване на имейл адрес и осигуряване на сигурността на профила — чл. 6, ал. 1, б. „е“ (легитимен интерес).',
        '- Фактуриране и счетоводна отчетност — чл. 6, ал. 1, б. „в“ (законово задължение).',
        '- Подобряване на аналитичните модели и на продукта — чл. 6, ал. 1, б. „е“ (легитимен интерес). {{TODO: потвърдете дали и в какъв вид се използват потребителски данни за тази цел}}',
        'Понастоящем платформата не изпраща маркетингови съобщения. Ако това се промени, ще бъде поискано отделно съгласие.',
      ],
    },
    {
      heading: '4. Получатели на данните',
      body: [
        'Данните могат да бъдат обработвани от доставчици, действащи като обработващи лични данни:',
        '- Хостинг и инфраструктура: {{TODO: доставчик и държава}}',
        '- Изпращане на имейли (потвърждение, възстановяване на парола): {{TODO: доставчик}}',
        '- Обработка на плащания: {{TODO: доставчик}}',
        'Не продаваме лични данни на трети лица.',
      ],
    },
    {
      heading: '5. Трансфер извън ЕИП',
      body: [
        '{{TODO: извършва ли се трансфер извън ЕИП и на какво основание — напр. стандартни договорни клаузи}}',
      ],
    },
    {
      heading: '6. Срок на съхранение',
      body: [
        'Данните за профила се съхраняват до неговото изтриване {{TODO: срок след изтриване на профила}}.',
        'Счетоводните документи се съхраняват в законоустановените срокове.',
        'Логове и технически данни: {{TODO: срок}}',
      ],
    },
    {
      heading: '7. Бисквитки и локално съхранение',
      body: [
        'Приложението не използва рекламни или проследяващи бисквитки. В локалното хранилище (localStorage) на Вашия браузър се записват:',
        '- токен за достъп (JWT), необходим за поддържане на активната сесия;',
        '- предпочитан език и тема на интерфейса;',
        '- състояние на страничното меню.',
        'Тези данни са технически необходими за работата на Услугата и не се използват за проследяване.',
        'Външни аналитични инструменти (напр. Google Analytics): {{TODO: използват ли се — ако да, е необходим банер за съгласие}}',
      ],
    },
    {
      heading: '8. Вашите права',
      body: [
        'Имате право на достъп, коригиране, изтриване, ограничаване на обработването, преносимост на данните и възражение срещу обработване, основано на легитимен интерес.',
        'Исканията се отправят на {{TODO: имейл за защита на данните}} и се разглеждат в едномесечен срок.',
        'Имате право на жалба до Комисията за защита на личните данни, гр. София, бул. „Проф. Цветан Лазаров“ № 2, www.cpdp.bg.',
      ],
    },
    {
      heading: '9. Сигурност',
      body: [
        'Паролите се съхраняват в хеширан вид, а комуникацията между браузъра и сървъра е криптирана (HTTPS). Достъпът до Услугата се осъществява чрез токен с ограничен срок на валидност.',
        'Допълнителни технически и организационни мерки: {{TODO: описание на мерките}}',
      ],
    },
    {
      heading: '10. Промени в политиката',
      body: [
        'При съществени промени ще Ви уведомим на посочения от Вас имейл адрес. Актуалната версия е винаги достъпна на тази страница.',
      ],
    },
  ],
};

const en: LegalDocument = {
  title: 'Privacy Policy',
  version: '2026-07-13-draft',
  effectiveDate: EFFECTIVE_DATE,
  isDraft: true,
  intro: [
    'This policy explains what personal data we collect through the Autolensio platform, on what legal basis we process it, and what rights you have under the General Data Protection Regulation (GDPR).',
  ],
  sections: [
    {
      heading: '1. Controller',
      body: [
        'The controller is {{TODO: full company name}}, company number (ЕИК) {{TODO: company number}}, address {{TODO: registered address}}.',
        '- Data protection contact: {{TODO: data protection email}}',
        '- Data Protection Officer: {{TODO: is a DPO appointed — not mandatory for every company}}',
      ],
    },
    {
      heading: '2. Data we collect',
      body: [
        'Account data you provide at registration: first and last name, email address, phone number, official-dealer status, dealership name and city (where applicable).',
        'Data you enter into the Service: vehicle records in the Garage section (make, model, year, mileage, price, sale status and similar), and saved analytics configurations.',
        'Usage data: queries against the analytics modules and monthly consumption against your plan limits.',
        'Technical data: {{TODO: what the server logs — IP address, browser type, request timestamps}}',
      ],
    },
    {
      heading: '3. Purposes and legal bases',
      body: [
        '- Creating and maintaining your account and providing the Service — Art. 6(1)(b) GDPR (performance of a contract).',
        '- Verifying your email and securing your account — Art. 6(1)(f) (legitimate interest).',
        '- Invoicing and accounting — Art. 6(1)(c) (legal obligation).',
        '- Improving the analytics models and the product — Art. 6(1)(f) (legitimate interest). {{TODO: confirm whether and in what form customer data is used for this}}',
        'The platform currently sends no marketing email. If that changes, separate consent will be requested.',
      ],
    },
    {
      heading: '4. Recipients',
      body: [
        'Data may be processed by providers acting as processors on our behalf:',
        '- Hosting and infrastructure: {{TODO: provider and country}}',
        '- Email delivery (verification, password reset): {{TODO: provider}}',
        '- Payment processing: {{TODO: provider}}',
        'We do not sell personal data.',
      ],
    },
    {
      heading: '5. Transfers outside the EEA',
      body: [
        '{{TODO: are there transfers outside the EEA, and on what safeguard — e.g. standard contractual clauses}}',
      ],
    },
    {
      heading: '6. Retention',
      body: [
        'Account data is kept until the account is deleted {{TODO: retention period after deletion}}.',
        'Accounting records are kept for the statutory period.',
        'Logs and technical data: {{TODO: retention period}}',
      ],
    },
    {
      heading: '7. Cookies and local storage',
      body: [
        'The application uses no advertising or tracking cookies. The following is stored in your browser’s localStorage:',
        '- an access token (JWT), needed to keep your session active;',
        '- your language and theme preference;',
        '- the collapsed/expanded state of the sidebar.',
        'These are strictly necessary for the Service to function and are not used for tracking.',
        'Third-party analytics (e.g. Google Analytics): {{TODO: are any in use — if so, a consent banner is required}}',
      ],
    },
    {
      heading: '8. Your rights',
      body: [
        'You have the right of access, rectification, erasure, restriction of processing, data portability, and objection to processing based on legitimate interest.',
        'Requests can be sent to {{TODO: data protection email}} and are answered within one month.',
        'You may lodge a complaint with the Bulgarian Commission for Personal Data Protection, Sofia, 2 Prof. Tsvetan Lazarov Blvd., www.cpdp.bg.',
      ],
    },
    {
      heading: '9. Security',
      body: [
        'Passwords are stored hashed and traffic between your browser and the server is encrypted (HTTPS). Access to the Service uses a token with a limited lifetime.',
        'Further technical and organisational measures: {{TODO: describe measures}}',
      ],
    },
    {
      heading: '10. Changes to this policy',
      body: [
        'We will notify you by email of material changes. The current version is always available on this page.',
      ],
    },
  ],
};

export const privacyDocument: LegalDocumentByLanguage = { bg, en };
