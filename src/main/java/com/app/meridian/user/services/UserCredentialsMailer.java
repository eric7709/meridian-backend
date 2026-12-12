package com.app.meridian.user.services;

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

@Slf4j
@Service
@RequiredArgsConstructor
public class UserCredentialsMailer {
    private final AuthProperties properties;
    private final ObjectProvider<JavaMailSender> senderProvider;
    public boolean send(String email, String fullName, String identifier, String password) {
        JavaMailSender sender = senderProvider.getIfAvailable();
        if (sender == null) {
            if (properties.logCredentialsWithoutMail()) log.warn("DEV ONLY - generated login for {} ({}): {} / {}", fullName, email, identifier, password);
            else log.warn("No mail server configured; login credentials for {} ({}) were not sent", fullName, email);
            return false;
        }
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.mailFrom()); helper.setTo(email); helper.setSubject("Your Meridian account details");
            helper.setText("Hello " + fullName + ",\n\nYour Meridian account is ready.\nLogin ID: " + identifier + "\nTemporary password: " + password + "\n\nSign in at: " + properties.loginUrl() + "\nPlease change your password after signing in.");
            sender.send(message); return true;
        } catch (MailException | MessagingException ex) { log.error("Could not send account credentials to {}", email, ex); return false; }
    }
}
