package com.autolendio.autolendio_analytics.domain.model.system;

/**
 * Why a message is allowed to be sent, which decides the consent it needs and the footer it gets.
 *
 * <ul>
 *   <li>{@link #TRANSACTIONAL} — a direct consequence of something the user just did (verify,
 *       reset, import finished). No consent check, no unsubscribe link: opting out of these would
 *       break the account.</li>
 *   <li>{@link #SERVICE} — product notifications about the user's own account (onboarding
 *       nudges, garage updates). Gated by {@code users.service_notifications}, opt-out.</li>
 *   <li>{@link #MARKETING} — campaigns and market news. Gated by {@code users.marketing_consent}.</li>
 *   <li>{@link #CONSUMER} — the one-off valuation report a landing-page visitor asked for. Not an
 *       account holder, so there is nothing to unsubscribe from.</li>
 * </ul>
 *
 * SERVICE and MARKETING carry a {@code List-Unsubscribe} header; the other two never do.
 */
public enum EmailCategory {
    TRANSACTIONAL,
    SERVICE,
    MARKETING,
    CONSUMER
}
