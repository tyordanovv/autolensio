package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.EmailMessage;

public final class EmailTemplates {

    private EmailTemplates() {}

    public static EmailMessage emailVerification(String toEmail, String firstName, String verificationLink) {
        return new EmailMessage(toEmail, "Потвърди имейл адреса си в Autolensio", buildEmailVerificationHtml(firstName, verificationLink));
    }

    public static EmailMessage passwordResetRequest(String toEmail, String firstName, String resetLink) {
        return new EmailMessage(toEmail, "Смени паролата си в Autolensio", buildPasswordResetRequestHtml(firstName, resetLink));
    }

    public static EmailMessage passwordChanged(String toEmail, String firstName) {
        return new EmailMessage(toEmail, "Паролата ти беше сменена", buildPasswordChangedHtml(firstName));
    }

    private static String buildEmailVerificationHtml(String firstName, String verificationLink) {
        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Потвърждение на имейл</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f4f6f8;font-family:Arial,sans-serif;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f4f6f8;padding:40px 0;">
                    <tr>
                      <td align="center">
                        <table width="600" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,0.08);">
                          <tr>
                            <td style="background-color:#1a56db;padding:32px 40px;">
                              <h1 style="margin:0;color:#ffffff;font-size:22px;font-weight:700;letter-spacing:-0.3px;">Autolensio</h1>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:40px;">
                              <h2 style="margin:0 0 16px;color:#111827;font-size:20px;font-weight:600;">Потвърди имейл адреса си</h2>
                              <p style="margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;">Здравей, %s,</p>
                              <p style="margin:0 0 24px;color:#374151;font-size:15px;line-height:1.6;">
                                Благодарим ти за регистрацията в Autolensio! Натисни бутона по-долу, за да потвърдиш имейл адреса си и да активираш профила си.
                                Линкът е валиден <strong>24 часа</strong>.
                              </p>
                              <table cellpadding="0" cellspacing="0" style="margin-bottom:24px;">
                                <tr>
                                  <td style="border-radius:6px;background-color:#1a56db;">
                                    <a href="%s" style="display:inline-block;padding:14px 28px;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;border-radius:6px;">
                                      Потвърди имейла
                                    </a>
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0 0 24px;color:#6b7280;font-size:13px;line-height:1.6;">
                                Ако бутонът не работи, копирай и постави този линк в браузъра си:<br/>
                                <a href="%s" style="color:#1a56db;word-break:break-all;">%s</a>
                              </p>
                              <p style="margin:0;color:#6b7280;font-size:13px;line-height:1.6;">
                                Ако не си създавал/а профил в Autolensio, можеш спокойно да игнорираш този имейл.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0;color:#9ca3af;font-size:12px;text-align:center;">
                                &copy; 2026 Autolensio. Всички права запазени.
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(firstName, verificationLink, verificationLink, verificationLink);
    }

    private static String buildPasswordResetRequestHtml(String firstName, String resetLink) {
        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Смяна на парола</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f4f6f8;font-family:Arial,sans-serif;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f4f6f8;padding:40px 0;">
                    <tr>
                      <td align="center">
                        <table width="600" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,0.08);">
                          <tr>
                            <td style="background-color:#1a56db;padding:32px 40px;">
                              <h1 style="margin:0;color:#ffffff;font-size:22px;font-weight:700;letter-spacing:-0.3px;">Autolensio</h1>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:40px;">
                              <h2 style="margin:0 0 16px;color:#111827;font-size:20px;font-weight:600;">Смяна на парола</h2>
                              <p style="margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;">Здравей, %s,</p>
                              <p style="margin:0 0 24px;color:#374151;font-size:15px;line-height:1.6;">
                                Получихме заявка за смяна на паролата ти. Натисни бутона по-долу, за да избереш нова.
                                Линкът е валиден <strong>1 час</strong>.
                              </p>
                              <table cellpadding="0" cellspacing="0" style="margin-bottom:24px;">
                                <tr>
                                  <td style="border-radius:6px;background-color:#1a56db;">
                                    <a href="%s" style="display:inline-block;padding:14px 28px;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;border-radius:6px;">
                                      Смени паролата
                                    </a>
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0 0 24px;color:#6b7280;font-size:13px;line-height:1.6;">
                                Ако бутонът не работи, копирай и постави този линк в браузъра си:<br/>
                                <a href="%s" style="color:#1a56db;word-break:break-all;">%s</a>
                              </p>
                              <table cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:24px;">
                                <tr>
                                  <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                                    <strong>Не си поискал/а това?</strong><br/>
                                    Ако не си поискал/а смяна на паролата, можеш спокойно да игнорираш този имейл. Паролата ти няма да бъде сменена.
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0;color:#6b7280;font-size:13px;line-height:1.6;">
                                Това е автоматично съобщение от Autolensio. Моля, не отговаряй на този имейл.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0;color:#9ca3af;font-size:12px;text-align:center;">
                                &copy; 2026 Autolensio. Всички права запазени.
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(firstName, resetLink, resetLink, resetLink);
    }

    private static String buildPasswordChangedHtml(String firstName) {
        return """
                <!DOCTYPE html>
                <html lang="bg">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Паролата беше сменена</title>
                </head>
                <body style="margin:0;padding:0;background-color:#f4f6f8;font-family:Arial,sans-serif;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#f4f6f8;padding:40px 0;">
                    <tr>
                      <td align="center">
                        <table width="600" cellpadding="0" cellspacing="0" style="background-color:#ffffff;border-radius:8px;overflow:hidden;box-shadow:0 2px 8px rgba(0,0,0,0.08);">
                          <tr>
                            <td style="background-color:#1a56db;padding:32px 40px;">
                              <h1 style="margin:0;color:#ffffff;font-size:22px;font-weight:700;letter-spacing:-0.3px;">Autolensio</h1>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:40px;">
                              <h2 style="margin:0 0 16px;color:#111827;font-size:20px;font-weight:600;">Паролата беше сменена</h2>
                              <p style="margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;">Здравей, %s,</p>
                              <p style="margin:0 0 24px;color:#374151;font-size:15px;line-height:1.6;">
                                Паролата ти беше успешно сменена. Ако ти си направил/а тази промяна, не е необходимо да предприемаш допълнителни действия.
                              </p>
                              <table cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:24px;">
                                <tr>
                                  <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                                    <strong>Не си правил/а тази промяна?</strong><br/>
                                    Ако не си сменял/а паролата си, моля свържи се незабавно с нашия екип за поддръжка, тъй като профилът ти може да е компрометиран.
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0;color:#6b7280;font-size:13px;line-height:1.6;">
                                Това е автоматично съобщение от Autolensio. Моля, не отговаряй на този имейл.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0;color:#9ca3af;font-size:12px;text-align:center;">
                                &copy; 2026 Autolensio. Всички права запазени.
                              </p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(firstName);
    }
}
