package com.dodibo.learncore.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;
    private final SpringTemplateEngine templateEngine;

    /** One address for every tenant: the sending service only accepts addresses of a domain we own. */
    @Value("${application.mailing.from}")
    private String fromAddress;

    @Async /* Since email sending may take some time, we send the email asynchronosly*/
    public void sendEmail(String to,
                         String username,
                         EmailTemplateName emailTemplateName,
                         String confirmationUrl,
                         String activationCode,
                         String subject,
                         EmailSender sender) throws MessagingException {

    String templateName;
    if(emailTemplateName == null){
        templateName = "confirm-email";
     } else{
        templateName = emailTemplateName.getName();
    }
        MimeMessage mimeMessage = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(
                mimeMessage,
                MimeMessageHelper.MULTIPART_MODE_MIXED,
                StandardCharsets.UTF_8.name()
        );
        Map<String, Object> properties = new HashMap<>();
        properties.put("username", username);
        properties.put("confirmationUrl", confirmationUrl);
        properties.put("activation_code", activationCode);

        Context context = new Context();
        context.setVariables(properties);

        setSender(helper, sender);
        helper.setTo(to);
        helper.setSubject(subject);

        String template = templateEngine.process(templateName, context);

        helper.setText(template, true);

        mailSender.send(mimeMessage);
    }

    private void setSender(MimeMessageHelper helper, EmailSender sender) throws MessagingException {
        try {
            helper.setFrom(fromAddress, sender.name());
        } catch (UnsupportedEncodingException exception) {
            throw new MessagingException("Cannot write the sender's name", exception);
        }
        if (StringUtils.hasText(sender.replyTo())) {
            try {
                helper.setReplyTo(new InternetAddress(sender.replyTo().strip(), true));
            } catch (AddressException exception) {
                // A mistake in the tenant's settings must not stop its students from receiving their code
                log.warn("Email of {} sent without a reply address: {}", sender.name(), exception.getMessage());
            }
        }
    }
}
