package com.familyhealth.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
class EmailSender {

    private final JavaMailSender mailSender;
    private final String from;
    private final String baseUrl;

    EmailSender(JavaMailSender mailSender,
                @Value("${app.mail.from}") String from,
                @Value("${app.base-url}") String baseUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.baseUrl = baseUrl;
    }

    void send(String to, String recipientName, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("[Family Health] " + subject);
        message.setText("Hi " + recipientName + ",\n\n" + body
                + "\n\nOpen Family Health: " + baseUrl
                + "\n\nYou can turn these emails off in Settings.");
        mailSender.send(message);
    }
}
