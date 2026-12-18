package com.app.meridian.auth.services;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.app.meridian.auth.AuthProperties;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Turns a reset token into the link the user actually clicks, and mails it when SMTP is configured.
 *
 * <p>The link points at the <em>frontend</em> — {@code meridian.auth.reset-link-base} — with the raw
 * token appended as {@code ?token=…}, so the page just has to read that query parameter and POST it
 * back to {@code /api/meridian/auth/reset-password} with the new password.
 *
 * <p>No mail server is required to run: {@link JavaMailSender} is auto-configured only when
 * {@code spring.mail.host} is set, so without one the link is logged instead of sent and the rest of
 * the flow behaves identically. Set {@code spring.mail.*} in {@code application.yml} (or the
 * environment) and the same code starts sending for real.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResetMailer {

    private final AuthProperties authProperties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    /** The URL that goes in the mail: frontend page + token. */
    public String linkFor(String rawToken) {
        String base = authProperties.resetLinkBase();
        if (base == null || base.isBlank()) {
            base = "http://localhost:3000/reset-password";
        }
        String token = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
        // {token} in the base supports path-style routes: /reset-password/{token}
        if (base.contains("{token}")) {
            return base.replace("{token}", token);
        }
        return base + (base.contains("?") ? "&" : "?") + "token=" + token;
    }

    public void sendResetToken(String email, String rawToken, Duration ttl) {
        String link = linkFor(rawToken);

        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            // no SMTP: the link is the only way to finish the flow, so it has to be readable here
            log.info("Password reset for {} — link: {} (valid for {} minutes)", email, link,
                    ttl.toMinutes());
            log.warn("spring.mail.host is not configured: the link above was logged, not mailed");
            return;
        }
        // with a mail server the token must not end up in the logs
        log.info("Password reset link mailed to {} (valid for {} minutes)", email, ttl.toMinutes());
        try {
            sender.send(compose(email, link, ttl));
        } catch (MailException | MessagingException e) {
            // the request has already been answered 202; a broken mail server must not leak whether
            // the address exists, and the token is still usable if the mail arrives late
            log.error("Could not send the password reset mail to {}", email, e);
        }
    }

    private MimeMessage compose(String email, String link, Duration ttl)
            throws MessagingException {
        MimeMessage message = mailSenderProvider.getObject().createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
        helper.setFrom(authProperties.mailFrom());
        helper.setTo(email);
        helper.setSubject("Reset your Meridian password");

        String minutes = String.valueOf(ttl.toMinutes());
        helper.setText(text(link, minutes), html(link, minutes));
        return message;
    }

    private String text(String link, String minutes) {
        return """
                Someone asked to reset the password for this Meridian account.

                Open this link to choose a new one:

                %s

                The link works once and expires in %s minutes.
                If this was not you, ignore this mail — your password stays as it is.
                """.formatted(link, minutes);
    }

    private String html(String link, String minutes) {
        return """
                <div style="font-family:system-ui,Segoe UI,Arial,sans-serif;max-width:520px;color:#111827">
                  <h2 style="margin:0 0 12px;font-size:20px">Reset your Meridian password</h2>
                  <p style="margin:0 0 20px;line-height:1.5">
                    Someone asked to reset the password for this account. Choose a new one here:
                  </p>
                  <p style="margin:0 0 20px">
                    <a href="%1$s"
                       style="display:inline-block;background:#1d4ed8;color:#ffffff;padding:12px 20px;
                              border-radius:8px;text-decoration:none;font-weight:600">
                      Choose a new password
                    </a>
                  </p>
                  <p style="margin:0 0 8px;font-size:13px;color:#4b5563">
                    The link works once and expires in %2$s minutes.
                  </p>
                  <p style="margin:0;font-size:13px;color:#4b5563">
                    If this was not you, ignore this mail — your password stays as it is.
                  </p>
                  <p style="margin:20px 0 0;font-size:12px;color:#6b7280;word-break:break-all">%1$s</p>
                </div>
                """.formatted(link, minutes);
    }
}
