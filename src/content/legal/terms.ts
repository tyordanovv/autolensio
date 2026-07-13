import { LegalDocument, LegalDocumentByLanguage } from './types';
import { TERMS_VERSION } from '@/lib/legal';

/**
 * DRAFT — not legal advice and not reviewed by a lawyer.
 *
 * This is a section skeleton for a Bulgarian/EU SaaS: the structure and the questions a lawyer
 * will need answered are here, the binding wording is not. Every `{{TODO: ...}}` marker is a
 * decision the company has to make. Do not set `isDraft: false` until a lawyer has signed off.
 */

const EFFECTIVE_DATE = '{{TODO: effective date}}';

const bg: LegalDocument = {
  title: 'Общи условия',
  version: TERMS_VERSION,
  effectiveDate: EFFECTIVE_DATE,
  isDraft: true,
  intro: [
    'Настоящите Общи условия уреждат достъпа и използването на платформата Autolensio („Услугата“). С регистрацията на профил Вие приемате тези условия и се съгласявате да бъдете обвързани от тях.',
    'Ако не сте съгласни с условията, не използвайте Услугата.',
  ],
  sections: [
    {
      heading: '1. Доставчик',
      body: [
        'Услугата се предоставя от {{TODO: пълно фирмено наименование}}, ЕИК {{TODO: ЕИК}}, със седалище и адрес на управление {{TODO: адрес}}.',
        '- Електронна поща за контакт: support@autolensio.com',
        '- ДДС номер: {{TODO: ДДС номер или „нерегистрирано по ЗДДС“}}',
        '- Надзорни органи: Комисия за защита на потребителите, Комисия за защита на личните данни.',
      ],
    },
    {
      heading: '2. Услугата',
      body: [
        'Autolensio предоставя аналитични данни за пазара на употребявани автомобили в България — включително оценки на цени, време до продажба и пазарни тенденции по марка, модел и генерация.',
        'Обхватът на Услугата зависи от избрания абонаментен план и може да бъде променян с оглед развитието на продукта.',
      ],
    },
    {
      heading: '3. Регистрация и профил',
      body: [
        'За използване на Услугата е необходима регистрация с валиден адрес на електронна поща, който подлежи на потвърждение.',
        'Вие се задължавате да предоставите верни и актуални данни и да пазите паролата си в тайна. Отговаряте за всички действия, извършени чрез Вашия профил.',
        'Профилът е личен и не може да бъде споделян или преотстъпван на трети лица без изричното съгласие на Доставчика.',
      ],
    },
    {
      heading: '4. Абонаментни планове и плащане',
      body: [
        'Услугата се предлага в различни планове с месечни лимити за брой модели и заявки.',
        '- Цени, период на таксуване и начин на плащане: {{TODO: ценова политика, автоматично подновяване, ДДС}}',
        '- Условия за отказ и възстановяване на суми: {{TODO: политика за възстановяване}}',
        '- Право на отказ по чл. 50 ЗЗП (14 дни): {{TODO: приложимо ли е — зависи от това дали потребителите са търговци или физически лица}}',
      ],
    },
    {
      heading: '5. Допустимо използване',
      body: [
        'Забранено е:',
        '- автоматизирано извличане (scraping), масово изтегляне или препродажба на данните от Услугата;',
        '- обратно инженерство, декомпилиране или опит за заобикаляне на технически ограничения;',
        '- използване на Услугата в нарушение на закона или по начин, който застрашава нейната сигурност или наличност.',
        'Доставчикът може да ограничи или прекрати достъпа при нарушение на тези правила.',
      ],
    },
    {
      heading: '6. Данни, въведени от потребителя',
      body: [
        'Данните за автомобили, които въвеждате в Услугата, остават Ваши. Предоставяте на Доставчика неизключително право да ги обработва, доколкото това е необходимо за предоставянето на Услугата.',
        'Използване на тези данни в анонимизиран/агрегиран вид за подобряване на аналитичните модели: {{TODO: желае ли компанията такова право и при какви условия}}',
      ],
    },
    {
      heading: '7. Характер на аналитичните данни',
      body: [
        'Аналитичните резултати представляват статистически оценки, изготвени въз основа на налични пазарни обяви и исторически данни. Те не са професионална оценка на стойността на конкретен автомобил, нито инвестиционен или правен съвет.',
        'Доставчикът не гарантира точността, пълнотата или актуалността на данните и не носи отговорност за търговски решения, взети въз основа на тях.',
      ],
    },
    {
      heading: '8. Наличност на Услугата',
      body: [
        'Доставчикът полага разумни усилия за непрекъсната работа на Услугата, но не гарантира липса на прекъсвания.',
        'Гарантирано ниво на услугата (SLA) и планирана поддръжка: {{TODO: поема ли компанията SLA ангажимент}}',
      ],
    },
    {
      heading: '9. Интелектуална собственост',
      body: [
        'Платформата, нейният софтуер, дизайн, бази данни и аналитични модели са собственост на Доставчика и са защитени от закона. Абонаментът предоставя право на ползване, но не прехвърля права на собственост.',
      ],
    },
    {
      heading: '10. Ограничаване на отговорността',
      body: [
        'В максималната степен, допустима от закона, Доставчикът не отговаря за пропуснати ползи, косвени или последващи вреди.',
        'Максимален размер на отговорността: {{TODO: таван на отговорността — напр. сумата, платена за последните 12 месеца}}',
      ],
    },
    {
      heading: '11. Прекратяване',
      body: [
        'Можете да прекратите профила си по всяко време чрез {{TODO: начин за прекратяване — в приложението или чрез имейл}}.',
        'Доставчикът може да прекрати или спре достъпа при съществено нарушение на настоящите условия или при неплащане.',
        'Съдба на данните след прекратяване: {{TODO: срок за изтриване/износ на данни}}',
      ],
    },
    {
      heading: '12. Изменения на условията',
      body: [
        'Доставчикът може да изменя настоящите условия. Всяка версия има номер и дата на влизане в сила.',
        'При съществени изменения потребителите се уведомяват предварително на посочения от тях имейл {{TODO: срок на предизвестие — напр. 30 дни}} и се изисква ново приемане.',
      ],
    },
    {
      heading: '13. Лични данни',
      body: [
        'Обработването на лични данни е уредено в Политиката за поверителност, която е неразделна част от настоящите условия.',
      ],
    },
    {
      heading: '14. Приложимо право и спорове',
      body: [
        'Прилага се българското законодателство.',
        'Споровете се решават по споразумение, а при непостигане на такова — от компетентния съд в {{TODO: седалище на компанията}}.',
        'При спор потребителите могат да се обърнат към Комисията за защита на потребителите или към Европейската платформа за онлайн решаване на спорове (ОРС): https://ec.europa.eu/consumers/odr',
      ],
    },
  ],
};

const en: LegalDocument = {
  title: 'Terms and Conditions',
  version: TERMS_VERSION,
  effectiveDate: EFFECTIVE_DATE,
  isDraft: true,
  intro: [
    'These Terms and Conditions govern access to and use of the Autolensio platform (the "Service"). By registering an account you accept these terms and agree to be bound by them.',
    'If you do not agree with them, do not use the Service.',
  ],
  sections: [
    {
      heading: '1. Provider',
      body: [
        'The Service is provided by {{TODO: full company name}}, company number (ЕИК) {{TODO: company number}}, registered at {{TODO: registered address}}.',
        '- Contact email: support@autolensio.com',
        '- VAT number: {{TODO: VAT number, or "not VAT registered"}}',
        '- Supervisory authorities: Bulgarian Consumer Protection Commission; Commission for Personal Data Protection.',
      ],
    },
    {
      heading: '2. The Service',
      body: [
        'Autolensio provides analytics on the Bulgarian used-car market, including price estimates, time-to-sell figures and market trends by make, model and generation.',
        'The scope of the Service depends on the subscription plan and may change as the product evolves.',
      ],
    },
    {
      heading: '3. Registration and account',
      body: [
        'Using the Service requires an account with a valid email address, which must be verified.',
        'You agree to provide accurate, current information and to keep your password confidential. You are responsible for all activity carried out through your account.',
        'Accounts are personal and may not be shared or transferred without the Provider’s express consent.',
      ],
    },
    {
      heading: '4. Plans and payment',
      body: [
        'The Service is offered in plans with monthly limits on models and queries.',
        '- Prices, billing period and payment methods: {{TODO: pricing, auto-renewal, VAT treatment}}',
        '- Cancellation and refunds: {{TODO: refund policy}}',
        '- Statutory 14-day right of withdrawal: {{TODO: does it apply — depends on whether users are traders or consumers}}',
      ],
    },
    {
      heading: '5. Acceptable use',
      body: [
        'You must not:',
        '- scrape, bulk-download or resell data obtained from the Service;',
        '- reverse engineer, decompile or attempt to circumvent technical limits;',
        '- use the Service unlawfully or in a way that threatens its security or availability.',
        'The Provider may limit or terminate access if these rules are breached.',
      ],
    },
    {
      heading: '6. Data you enter',
      body: [
        'Vehicle data you enter into the Service remains yours. You grant the Provider a non-exclusive right to process it as far as necessary to provide the Service.',
        'Use of that data in anonymised/aggregated form to improve the analytics models: {{TODO: does the company want this right, and on what terms}}',
      ],
    },
    {
      heading: '7. Nature of the analytics',
      body: [
        'Analytics output consists of statistical estimates derived from available listings and historical data. It is not a professional valuation of any individual vehicle, nor investment or legal advice.',
        'The Provider does not warrant the accuracy, completeness or timeliness of the data and is not liable for commercial decisions taken on the basis of it.',
      ],
    },
    {
      heading: '8. Availability',
      body: [
        'The Provider makes reasonable efforts to keep the Service running but does not guarantee uninterrupted availability.',
        'Service level commitments (SLA) and planned maintenance: {{TODO: does the company commit to an SLA}}',
      ],
    },
    {
      heading: '9. Intellectual property',
      body: [
        'The platform, its software, design, databases and analytics models belong to the Provider and are protected by law. A subscription grants a right to use the Service; it transfers no ownership.',
      ],
    },
    {
      heading: '10. Limitation of liability',
      body: [
        'To the maximum extent permitted by law, the Provider is not liable for lost profits or indirect or consequential damages.',
        'Liability cap: {{TODO: cap — e.g. fees paid over the preceding 12 months}}',
      ],
    },
    {
      heading: '11. Termination',
      body: [
        'You may close your account at any time via {{TODO: how — in-app or by email}}.',
        'The Provider may suspend or terminate access for material breach of these terms or for non-payment.',
        'What happens to your data after termination: {{TODO: deletion / export period}}',
      ],
    },
    {
      heading: '12. Changes to these terms',
      body: [
        'The Provider may amend these terms. Each version carries a number and an effective date.',
        'For material changes, users are notified in advance by email {{TODO: notice period — e.g. 30 days}} and must accept the new version.',
      ],
    },
    {
      heading: '13. Personal data',
      body: [
        'Processing of personal data is governed by the Privacy Policy, which forms an integral part of these terms.',
      ],
    },
    {
      heading: '14. Governing law and disputes',
      body: [
        'Bulgarian law applies.',
        'Disputes are settled by agreement where possible, failing which by the competent court in {{TODO: company seat}}.',
        'Consumers may also contact the Bulgarian Consumer Protection Commission or use the EU Online Dispute Resolution platform: https://ec.europa.eu/consumers/odr',
      ],
    },
  ],
};

export const termsDocument: LegalDocumentByLanguage = { bg, en };
