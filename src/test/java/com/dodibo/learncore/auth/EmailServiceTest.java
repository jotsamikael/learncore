package com.dodibo.learncore.auth;

import com.dodibo.learncore.email.EmailSender;
import com.dodibo.learncore.email.EmailService;
import com.dodibo.learncore.email.EmailTemplateName;
import com.dodibo.learncore.tenant.Tenant;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Every tenant writes in its own name, from the same address. */
class EmailServiceTest {

    @Test
    void writesInTheNameOfTheTenant() throws Exception {
        MimeMessage email = send(tenant("Académie 600, Paris", "contact@academie.test"));
        assertFrom(email, "Académie 600, Paris");
        assertThat(email.getReplyTo()).containsExactly(new InternetAddress("contact@academie.test"));
        assertThat(email.getRecipients(Message.RecipientType.TO))
                .containsExactly(new InternetAddress("ines@test.local"));
    }

    /** Without a Reply-To header, answers go to the From address. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" ", "not an address", "a@b.test\r\nBcc: x@y.test"})
    void isStillSentWhenTheTenantHasNoUsableAddress(String address) throws Exception {
        MimeMessage email = send(tenant("Objectif 600", address));
        assertFrom(email, "Objectif 600");
        assertThat(email.getHeader("Reply-To")).isNull();
        assertThat(email.getHeader("Bcc")).isNull();
    }

    @Test
    void learnCoreWritesToPlatformStaff() throws Exception {
        MimeMessage email = send(null);
        assertFrom(email, "LearnCore");
        assertThat(email.getHeader("Reply-To")).isNull();
    }

    private static void assertFrom(MimeMessage email, String name) throws Exception {
        assertThat(email.getFrom()).hasSize(1);
        InternetAddress from = (InternetAddress) email.getFrom()[0];
        assertThat(from.getAddress()).isEqualTo("no-reply@learncore.test");
        assertThat(from.getPersonal()).isEqualTo(name);
    }

    private static Tenant tenant(String name, String email) {
        return Tenant.builder().name(name).email(email).build();
    }

    private static MimeMessage send(Tenant tenant) throws Exception {
        MimeMessage email = new MimeMessage(Session.getInstance(new Properties()));
        JavaMailSender mailSender = mock(JavaMailSender.class);
        when(mailSender.createMimeMessage()).thenReturn(email);
        ClassLoaderTemplateResolver templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templates);
        EmailService service = new EmailService(mailSender, engine);
        ReflectionTestUtils.setField(service, "fromAddress", "no-reply@learncore.test");

        service.sendEmail("ines@test.local", "Inès", EmailTemplateName.ACTIVATE_ACCOUNT,
                "http://localhost", "123456", "Subject", EmailSender.of(tenant));
        verify(mailSender).send(email);
        return email;
    }
}
