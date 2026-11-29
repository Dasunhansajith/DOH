package lk.doh.notification;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import lk.doh.config.NotificationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

/**
 * Configurable Jakarta Mail SMTP transactional email provider.
 * Remains safely dormant in development when SMTP credentials/sender settings are omitted.
 */
@Component
@ConditionalOnProperty(prefix = "app.notification", name = "provider", havingValue = "smtp", matchIfMissing = true)
public class SmtpTransactionalEmailProvider implements TransactionalEmailProvider {

    private final NotificationProperties notificationProperties;

    public SmtpTransactionalEmailProvider(NotificationProperties notificationProperties) {
        this.notificationProperties = notificationProperties;
    }

    @Override
    public String getProviderName() {
        return "smtp";
    }

    @Override
    public boolean isConfigured() {
        if (!notificationProperties.isEmailEnabled()) {
            return false;
        }
        NotificationProperties.Smtp smtp = notificationProperties.getSmtp();
        NotificationProperties.Sender sender = notificationProperties.getSender();
        if (isBlank(smtp.getHost()) || isBlank(sender.getFromAddress())) {
            return false;
        }
        if (smtp.isAuth()) {
            return !isBlank(smtp.getUsername()) && !isBlank(smtp.getPassword());
        }
        return true;
    }

    @Override
    public EmailSendResult sendEmail(TransactionalEmailMessage message) {
        if (!isConfigured()) {
            throw new EmailDeliveryException(
                "SMTP email provider is not configured for outbound delivery.",
                true
            );
        }

        String toAddress = EmailHeaderSanitizer.requireValidEmailAddress(
            message.toEmail(),
            "recipient"
        );
        String subject = EmailHeaderSanitizer.requireSafeHeaderValue(message.subject(), "subject");
        String fromAddress = EmailHeaderSanitizer.requireValidEmailAddress(
            notificationProperties.getSender().getFromAddress(),
            "fromAddress"
        );
        String fromName = EmailHeaderSanitizer.requireSafeHeaderValue(
            notificationProperties.getSender().getFromName(),
            "fromName"
        );

        JavaMailSender mailSender = buildMailSender();
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                mimeMessage,
                MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                StandardCharsets.UTF_8.name()
            );
            helper.setFrom(new InternetAddress(fromAddress, fromName, StandardCharsets.UTF_8.name()));
            helper.setTo(toAddress);
            helper.setSubject(subject);

            String replyTo = notificationProperties.getSender().getReplyTo();
            if (!isBlank(replyTo)) {
                helper.setReplyTo(
                    EmailHeaderSanitizer.requireValidEmailAddress(replyTo, "replyTo")
                );
            }

            helper.setText(message.plainTextBody(), message.htmlBody());
            mailSender.send(mimeMessage);

            String messageId = mimeMessage.getMessageID();
            return new EmailSendResult(getProviderName(), messageId);
        } catch (MailAuthenticationException ex) {
            throw new EmailDeliveryException(
                "SMTP authentication failed while sending notification email.",
                true,
                ex
            );
        } catch (MailParseException ex) {
            throw new EmailDeliveryException(
                "Failed to construct email payload.",
                false,
                ex
            );
        } catch (MailException | MessagingException | UnsupportedEncodingException ex) {
            throw new EmailDeliveryException(
                "SMTP transport error while sending notification email.",
                true,
                ex
            );
        }
    }

    protected JavaMailSender buildMailSender() {
        NotificationProperties.Smtp smtp = notificationProperties.getSmtp();
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(smtp.getHost().trim());
        sender.setPort(smtp.getPort());
        if (!isBlank(smtp.getUsername())) {
            sender.setUsername(smtp.getUsername().trim());
        }
        if (!isBlank(smtp.getPassword())) {
            sender.setPassword(smtp.getPassword());
        }
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", String.valueOf(smtp.isAuth()));
        props.put("mail.smtp.starttls.enable", String.valueOf(smtp.isStarttls()));
        props.put("mail.smtp.starttls.required", String.valueOf(smtp.isStarttlsRequired()));
        props.put("mail.smtp.ssl.enable", String.valueOf(smtp.isSsl()));
        props.put("mail.smtp.connectiontimeout", String.valueOf(smtp.getConnectionTimeoutMs()));
        props.put("mail.smtp.timeout", String.valueOf(smtp.getTimeoutMs()));
        props.put("mail.smtp.writetimeout", String.valueOf(smtp.getWriteTimeoutMs()));
        return sender;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

