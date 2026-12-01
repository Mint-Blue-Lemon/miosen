package com.eighteenChen.service;

import com.eighteenChen.Notice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailService {
    private final JavaMailSender sender;

    @Value("${email.username:}")
    private String from;

    public boolean emailUserNotice(Notice notice, String email) {
        return sendSimpleEmail(notice.getTitle(), notice.getContent(), email);
    }

    public boolean sendSimpleEmail(String subject, String content, String... recipients) {
        if (from == null || from.isBlank()) {
            log.warn("SMTP sender is not configured");
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setSubject(subject);
            message.setText(content);
            message.setTo(recipients);
            message.setFrom(from);
            sender.send(message);
            return true;
        } catch (RuntimeException ex) {
            log.warn("Email delivery failed: {}", ex.getClass().getSimpleName());
            return false;
        }
    }
}
