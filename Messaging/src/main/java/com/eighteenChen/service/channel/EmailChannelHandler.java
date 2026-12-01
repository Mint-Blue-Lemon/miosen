package com.eighteenChen.service.channel;

import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.service.EmailService;
import com.eighteenChen.service.INotifyChannelAccountService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

@Component("emailChannelHandler")
@Slf4j
public class EmailChannelHandler implements ChannelHandler {

    private final EmailService emailService;
    private final INotifyChannelAccountService accountService;

    @Autowired
    public EmailChannelHandler(EmailService emailService, INotifyChannelAccountService accountService) {
        this.emailService = emailService;
        this.accountService = accountService;
    }

    EmailChannelHandler(EmailService emailService) {
        this(emailService, null);
    }

    @Override
    public ChannelSendResult send(ChannelMessage message) {
        try {
            NotifyChannelAccount account = accountService == null ? null
                    : accountService.findAvailable(message.channelAccountId(), "email");
            boolean success = account == null
                    ? emailService.sendSimpleEmail(message.title(), message.content(), message.recipient())
                    : sendWithAccount(account, message);
            return success
                    ? ChannelSendResult.ok()
                    : ChannelSendResult.failure("EMAIL_SEND_FAILED", "Mail sender returned false");
        } catch (Exception e) {
            log.error("Email notification failed: recipient={}", message.recipient(), e);
            return ChannelSendResult.failure("EMAIL_SEND_EXCEPTION", e.getMessage());
        }
    }

    private boolean sendWithAccount(NotifyChannelAccount account, ChannelMessage message) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(account.getHost());
        sender.setPort(account.getPort());
        sender.setUsername(account.getUsername());
        sender.setPassword(accountService.decryptSecret(account));
        sender.setDefaultEncoding("UTF-8");
        sender.getJavaMailProperties().setProperty("mail.smtp.auth", "true");
        sender.getJavaMailProperties().setProperty("mail.smtp.ssl.enable",
                String.valueOf(Integer.valueOf(1).equals(account.getSslEnabled())));
        sender.getJavaMailProperties().setProperty("mail.smtp.starttls.enable",
                String.valueOf(Integer.valueOf(1).equals(account.getStarttlsEnabled())));

        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(account.getSenderAddress());
        mail.setTo(message.recipient());
        mail.setSubject(message.title());
        mail.setText(message.content());
        sender.send(mail);
        return true;
    }
}
