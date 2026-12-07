package com.school.api.service;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromAddress;

    @Value("${spring.mail.sender-name}")
    private String senderName;

    public void sendOtpEmail(String toEmail, String otp) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(new InternetAddress(fromAddress, senderName));
            helper.setTo(toEmail);
            helper.setSubject("Your OTP Code");
            helper.setText("Your verification code is: " + otp + "\n\nThis code will expire in 5 minutes.", false);

            mailSender.send(message);
            log.info("Sent OTP email to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send OTP email to {}", toEmail, e);
            throw new RuntimeException("Failed to send email");
        }
    }

    public void sendWelcomeStudentEmail(String toEmail, String studentId, String password) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(new InternetAddress(fromAddress, senderName));
            helper.setTo(toEmail);
            helper.setSubject("Welcome to EduFlow - Student Account");
            helper.setText("Welcome to EduFlow!\n\n" +
                    "Your student portal account has been created successfully.\n" +
                    "Student ID: " + studentId + "\n" +
                    "Email: " + toEmail + "\n" +
                    "Temporary Password: " + password + "\n\n" +
                    "Please login and update your password immediately.", false);

            mailSender.send(message);
            log.info("Sent Welcome email to: {}", toEmail);
        } catch (Exception e) {
            log.error("Failed to send Welcome email to {}", toEmail, e);
            // Non-blocking log, typically doesn't crash the student creation if email fails
            // during testing unless strict
        }
    }
}
