package com.autolendio.autolendio_analytics.application.email;

import com.autolendio.autolendio_analytics.domain.model.EmailMessage;

public final class EmailTemplates {

    private EmailTemplates() {}

    public static EmailMessage passwordResetRequest(String toEmail, String firstName, String resetLink) {
        return new EmailMessage(toEmail, "Reset your Autolensio password", buildPasswordResetRequestHtml(firstName, resetLink));
    }

    public static EmailMessage passwordChanged(String toEmail, String firstName) {
        return new EmailMessage(toEmail, "Your password has been changed", buildPasswordChangedHtml(firstName));
    }

    private static String buildPasswordResetRequestHtml(String firstName, String resetLink) {
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Reset Your Password</title>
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
                              <h2 style="margin:0 0 16px;color:#111827;font-size:20px;font-weight:600;">Reset Your Password</h2>
                              <p style="margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;">Hi %s,</p>
                              <p style="margin:0 0 24px;color:#374151;font-size:15px;line-height:1.6;">
                                We received a request to reset your password. Click the button below to choose a new one.
                                This link is valid for <strong>1 hour</strong>.
                              </p>
                              <table cellpadding="0" cellspacing="0" style="margin-bottom:24px;">
                                <tr>
                                  <td style="border-radius:6px;background-color:#1a56db;">
                                    <a href="%s" style="display:inline-block;padding:14px 28px;color:#ffffff;font-size:15px;font-weight:600;text-decoration:none;border-radius:6px;">
                                      Reset Password
                                    </a>
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0 0 24px;color:#6b7280;font-size:13px;line-height:1.6;">
                                If the button doesn't work, copy and paste this link into your browser:<br/>
                                <a href="%s" style="color:#1a56db;word-break:break-all;">%s</a>
                              </p>
                              <table cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:24px;">
                                <tr>
                                  <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                                    <strong>Didn't request this?</strong><br/>
                                    If you did not request a password reset, you can safely ignore this email. Your password will not change.
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0;color:#6b7280;font-size:13px;line-height:1.6;">
                                This is an automated message from Autolensio. Please do not reply to this email.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0;color:#9ca3af;font-size:12px;text-align:center;">
                                &copy; 2026 Autolensio. All rights reserved.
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
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>Password Changed</title>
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
                              <h2 style="margin:0 0 16px;color:#111827;font-size:20px;font-weight:600;">Password Changed</h2>
                              <p style="margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;">Hi %s,</p>
                              <p style="margin:0 0 24px;color:#374151;font-size:15px;line-height:1.6;">
                                Your password was successfully updated. If you made this change, no further action is needed.
                              </p>
                              <table cellpadding="0" cellspacing="0" style="background-color:#fef3c7;border-left:4px solid #f59e0b;border-radius:4px;margin-bottom:24px;">
                                <tr>
                                  <td style="padding:16px 20px;color:#92400e;font-size:14px;line-height:1.5;">
                                    <strong>Didn't make this change?</strong><br/>
                                    If you did not change your password, please contact our support team immediately, as your account may be compromised.
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0;color:#6b7280;font-size:13px;line-height:1.6;">
                                This is an automated message from Autolensio. Please do not reply to this email.
                              </p>
                            </td>
                          </tr>
                          <tr>
                            <td style="background-color:#f9fafb;padding:24px 40px;border-top:1px solid #e5e7eb;">
                              <p style="margin:0;color:#9ca3af;font-size:12px;text-align:center;">
                                &copy; 2026 Autolensio. All rights reserved.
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
