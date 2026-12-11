package com.app.meridian.student.services;

import java.nio.charset.StandardCharsets;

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
 * Emails a newly registered student their admission number (the login) and generated password.
 *
 * <p>Never throws: registration has already been committed when this runs, and a broken mail server
 * must not undo it. The result says whether the mail went out so the caller can fall back.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudentCredentialsMailer {

    private final AuthProperties authProperties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    /** @return true when the mail was handed to the mail server. */
    public boolean send(String email, String fullName, String admissionNo, String password) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            if (authProperties.logCredentialsWithoutMail()) {
                log.warn("DEV ONLY - no mail server. Login for {} ({}): identifier={} password={}",
                        fullName, email, admissionNo, password);
            } else {
                log.warn("No mail server is configured, so the login details for {} ({}) were not sent",
                        fullName, email);
            }
            return false;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(authProperties.mailFrom());
            helper.setTo(email);
            helper.setSubject("Your Meridian student account");
            helper.setText(text(fullName, admissionNo, password), html(fullName, admissionNo, password));
            sender.send(message);
            log.info("Login details mailed to {}", email);
            return true;
        } catch (MailException | MessagingException e) {
            log.error("Could not mail the login details to {}", email, e);
            return false;
        }
    }

    private String text(String fullName, String admissionNo, String password) {
        return """
                Hello %s,

                Your Meridian student account is ready.

                Sign in at: %s
                Admission number (username): %s
                Password: %s

                Please change this password after you sign in. If you lose it, use "Forgot password" on the sign-in page.
                """.formatted(fullName, authProperties.loginUrl(), admissionNo, password);
    }

    private String html(String fullName, String admissionNo, String password) {
        return """
                <div style="font-family:system-ui,Segoe UI,Arial,sans-serif;max-width:520px;color:#111827">
                  <h2 style="margin:0 0 12px;font-size:20px">Your Meridian student account</h2>
                  <p style="margin:0 0 16px;line-height:1.5">Hello %1$s, your account is ready.</p>
                  <table style="border-collapse:collapse;margin:0 0 16px">
                    <tr><td style="padding:4px 16px 4px 0;color:#4b5563">Admission number</td><td><b>%2$s</b></td></tr>
                    <tr><td style="padding:4px 16px 4px 0;color:#4b5563">Password</td><td><b style="font-family:monospace">%3$s</b></td></tr>
                  </table>
                  <p style="margin:0 0 20px"><a href="%4$s" style="display:inline-block;background:#1d4ed8;color:#ffffff;padding:12px 20px;border-radius:8px;text-decoration:none;font-weight:600">Sign in</a></p>
                  <p style="margin:0;font-size:13px;color:#4b5563">Please change this password after you sign in. If you lose it, use &ldquo;Forgot password&rdquo; on the sign-in page.</p>
                </div>
                """.formatted(fullName, admissionNo, password, authProperties.loginUrl());
    }
}
