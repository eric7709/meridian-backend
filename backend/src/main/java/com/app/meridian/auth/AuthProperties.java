package com.app.meridian.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param exposeResetToken when true the forgot-password response also carries the token and the
 *                         ready-made link. Convenient for an API-only setup, a dev machine with no
 *                         mail server, and the smoke test. Keep it false in production.
 * @param resetLinkBase    where the first half of the mailed link points: the frontend page that
 *                         asks for the new password. The raw token is appended as {@code ?token=…}.
 * @param mailFrom         From: address on the reset mail. Most SMTP providers reject anything that
 *                         is not one of your verified senders.
 * @param loginUrl         the sign-in page named in the "your account is ready" mail.
 * @param logCredentialsWithoutMail dev only: when no mail server is set up, write a new student's
 *                         generated password to the log so the account can still be used. Never
 *                         turn this on in production.
 */
@ConfigurationProperties(prefix = "meridian.auth")
public record AuthProperties(
        @DefaultValue("false") boolean exposeResetToken,
        @DefaultValue("http://localhost:3000/reset-password") String resetLinkBase,
        @DefaultValue("no-reply@meridian.local") String mailFrom,
        @DefaultValue("http://localhost:3000/login") String loginUrl,
        @DefaultValue("false") boolean logCredentialsWithoutMail) {
}
