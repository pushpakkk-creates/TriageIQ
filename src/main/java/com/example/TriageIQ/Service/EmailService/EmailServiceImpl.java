package com.example.TriageIQ.Service.EmailService;

import com.example.TriageIQ.Entity.Enum.Role;
import com.example.TriageIQ.Entity.User;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailServiceImpl implements EmailService {
    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String fromEmail;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    @Override
    public void sendVerificationEmail(User user, String token) {
        String link = appLink("/api/auth/verify-email?token=" + token);
        String name = escape(user.getName());
        sendHtmlEmail(user.getEmail(), "Verify your TriageIQ account",
                "Confirm your email to get started",
                "<p>Hi " + name + ",</p><p>Thanks for creating a TriageIQ account. Confirm your email address to activate your account and access your support workspace.</p>",
                "Verify email address", link,
                "This verification link expires after the configured time period. If you did not create this account, you can safely ignore this email.",
                "Hi " + user.getName() + ",\n\nThanks for creating a TriageIQ account. Verify your email address to activate it:\n" + link
                        + "\n\nThis link expires after the configured time period. If you did not create this account, you can ignore this email.");
    }

    @Override
    public void sendTicketResolvedEmail(String customerEmail, String customerName, Long ticketId, String ticketSubject) {
        sendTicketResolvedEmailBody(customerEmail, customerName, ticketId, ticketSubject);
        log.info("Sent resolved notification for ticket {}", ticketId);
    }

    private void sendTicketResolvedEmailBody(String customerEmail, String customerName, Long ticketId, String ticketSubject) {
        String link = frontendLink("/?ticket=" + ticketId);
        String name = escape(customerName);
        String subject = escape(ticketSubject);
        String state = "resolved";
        String heading = "Your ticket has been resolved";
        String message = "Our team has marked your support request as resolved. If the issue is still affecting you, reopen the ticket and we will take another look.";
        sendHtmlEmail(customerEmail, "Your ticket is " + state, heading,
                "<p>Hi " + name + ",</p><p>Here is an update on your support request:</p>"
                        + "<div style=\"margin:20px 0;padding:16px 18px;background:#f5f7fc;border:1px solid #e6ebf4;border-radius:10px\">"
                        + "<div style=\"font-size:16px;font-weight:700;color:#243550\">" + subject + "</div></div>"
                        + "<p>" + message + "</p>",
                "View ticket", link, "TriageIQ Support Team",
                "Hi " + customerName + ",\n\nYour ticket (" + ticketSubject + ") is resolved.\n\n"
                        + message + "\n\nView ticket: " + link);
    }

    @Override
    @Async
    public void sendStaffInviteEmail(String email, String userName, String temporaryPassword, Role role) {
        String link = frontendLink("/?role=" + role.name());
        String name = escape(userName);
        String roleLabel = role.name().toLowerCase();
        String credentials = "<div style=\"margin:20px 0;padding:16px 18px;background:#f5f7fc;border:1px solid #e6ebf4;border-radius:10px\">"
                + "<div style=\"font-size:11px;color:#8290a5;text-transform:uppercase;letter-spacing:1px\">Your sign-in details</div>"
                + "<p style=\"margin:12px 0 6px\"><strong>Email</strong><br>" + escape(email) + "</p>"
                + "<p style=\"margin:6px 0 0\"><strong>Temporary password</strong><br><code style=\"font-size:14px;color:#253c66\">"
                + escape(temporaryPassword) + "</code></p></div>";
        String plain = "Hi " + userName + ",\n\nAn administrator created a TriageIQ " + roleLabel + " account for you.\n\n"
                + "Email: " + email + "\nTemporary password: " + temporaryPassword + "\n\n"
                + "Sign in at " + link + " and change your password when prompted. If you were not expecting this account, contact your administrator.";
        sendHtmlEmail(email, "Your TriageIQ " + roleLabel + " account is ready",
                "Welcome to the TriageIQ support workspace",
                "<p>Hi " + name + ",</p><p>An administrator has created a <strong>" + escape(roleLabel)
                        + " account</strong> for you. Use the credentials below to sign in. You will be prompted to choose a new password before continuing.</p>"
                        + credentials,
                "Sign in to TriageIQ", link,
                "Keep your temporary password private. If you were not expecting this invitation, contact your administrator.", plain);
    }

    private void sendHtmlEmail(String to, String subject, String heading, String content,
                               String buttonLabel, String buttonUrl, String footerNote, String plainText) {
        String safeHeading = escape(heading);
        String safeButton = escape(buttonLabel);
        String safeUrl = escape(buttonUrl);
        String html = "<!doctype html><html><body style=\"margin:0;padding:0;background:#f4f6fa;font-family:Arial,Helvetica,sans-serif;color:#30415c\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#f4f6fa;padding:32px 12px\"><tr><td align=\"center\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:600px;background:#fff;border:1px solid #e5eaf2;border-radius:14px;overflow:hidden\">"
                + "<tr><td style=\"padding:22px 30px;background:#192b46;color:#fff\"><div style=\"font-size:20px;font-weight:700;letter-spacing:-.4px\">Triage<span style=\"color:#8ea9ff\">IQ</span></div>"
                + "<div style=\"margin-top:4px;color:#c2cee2;font-size:10px;letter-spacing:1.4px\">SUPPORT WORKSPACE</div></td></tr>"
                + "<tr><td style=\"padding:30px\"><h1 style=\"margin:0 0 18px;font-size:23px;line-height:1.3;color:#1d2e49\">" + safeHeading + "</h1>"
                + "<div style=\"font-size:14px;line-height:1.7;color:#53627a\">" + content + "</div>"
                + "<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:25px 0 20px\"><tr><td bgcolor=\"#496fe3\" style=\"border-radius:8px\"><a href=\"" + safeUrl
                + "\" style=\"display:inline-block;padding:13px 20px;color:#fff;text-decoration:none;font-size:13px;font-weight:700\">" + safeButton + "</a></td></tr></table>"
                + "<p style=\"margin:0;font-size:12px;line-height:1.6;color:#8390a3\">" + escape(footerNote) + "</p></td></tr>"
                + "<tr><td style=\"padding:17px 30px;background:#fafbfd;border-top:1px solid #edf0f5;color:#8b96a8;font-size:11px\">TriageIQ Support Team</td></tr>"
                + "</table><div style=\"max-width:600px;padding:14px 8px;color:#a0a9b7;font-size:10px;line-height:1.5\">This is an automated message from TriageIQ. Please do not reply directly to this email.</div>"
                + "</td></tr></table></body></html>";
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            // The two-argument setText(plain, html) creates an alternative
            // multipart body. MimeMessageHelper must be in multipart mode or
            // registration and all other templated emails fail before SMTP.
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(fromEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(plainText, html);
            mailSender.send(mimeMessage);
        } catch (MessagingException ex) {
            throw new IllegalStateException("Could not create the TriageIQ email", ex);
        }
    }

    private String appLink(String path) {
        return baseUrl.replaceAll("/+$", "") + path;
    }

    private String frontendLink(String path) {
        return frontendBaseUrl.replaceAll("/+$", "") + path;
    }

    private String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
