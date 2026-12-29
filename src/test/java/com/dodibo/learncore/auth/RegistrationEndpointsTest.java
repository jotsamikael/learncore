package com.dodibo.learncore.auth;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.email.EmailService;
import com.dodibo.learncore.email.EmailTemplateName;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.Token;
import com.dodibo.learncore.user.TokenRepository;
import com.dodibo.learncore.user.User;
import com.dodibo.learncore.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Creating an account from the mobile app, then confirming the email address.
 * Not transactional: a refused code must really be counted although the request fails.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RegistrationEndpointsTest {

    private static final int EMAIL_ALREADY_USED = 414;
    private static final int USERNAME_TAKEN = 415;

    @Autowired MockMvc mockMvc;
    @Autowired TenantRepository tenantRepository;
    @Autowired UserRepository userRepository;
    @Autowired TokenRepository tokenRepository;
    @MockitoBean EmailService emailService;

    private Tenant tenant;
    private String email;

    @BeforeEach
    void createTenant() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(Tenant.builder().slug("tenant-" + suffix).name(suffix).active(true).build());
        email = "ines-" + suffix + "@test.local";
    }

    @Test
    void usernameEmailAndPasswordAreEnough() throws Exception {
        register("Ines_600", email).andExpect(status().isAccepted());

        // The email greets the student by username, not "null null"
        verify(emailService).sendEmail(eq(email), eq("Ines_600"), eq(EmailTemplateName.ACTIVATE_ACCOUNT),
                any(), any(), any(), any());

        activate(email, lastCode(email)).andExpect(status().isOk());
        login().andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.firstname").isEmpty());
    }

    @Test
    void optionalDetailsAreStillSavedWhenGiven() throws Exception {
        send("register", """
                {"username":"Ines_600","email":"%s","password":"password1",
                 "firstname":" Ines ","lastname":"Diallo","dateOfBirth":"2000-01-31"}""".formatted(email))
                .andExpect(status().isAccepted());

        assertThat(student(email).getFirstname()).isEqualTo("Ines");
        assertThat(student(email).fullName()).isEqualTo("Ines Diallo");
        assertThat(student(email).getDateOfBirth()).isEqualTo("2000-01-31");
    }

    @Test
    void invalidDetailsAreRefused() throws Exception {
        register("   ", email).andExpect(status().isBadRequest());
        register("Ines_600", "not-an-email").andExpect(status().isBadRequest());
        register("Ines_600", "a".repeat(60) + "@" + "b".repeat(60) + "." + "c".repeat(40) + ".com")
                .andExpect(status().isBadRequest());
        send("register", """
                {"username":"Ines_600","email":"%s","password":"short"}""".formatted(email))
                .andExpect(status().isBadRequest());
        send("register", """
                {"username":"Ines_600","email":"%s","password":"password1","dateOfBirth":"%s"}"""
                .formatted(email, LocalDate.now().plusDays(2))).andExpect(status().isBadRequest());
    }

    @Test
    void appCanTellWhichFieldIsAlreadyUsed() throws Exception {
        register("Ines_600", email).andExpect(status().isAccepted());

        register("Someone", email.toUpperCase()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(EMAIL_ALREADY_USED));
        register("Ines_600", "other-" + email).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.businessErrorCode").value(USERNAME_TAKEN));
    }

    @Test
    void codeActivatesOnlyTheAccountItWasSentTo() throws Exception {
        String other = "other-" + email;
        register("Ines_600", email);
        register("Other", other);

        activate(other, lastCode(email)).andExpect(status().isNotFound());
        send("activate-account", "{\"token\":\"%s\"}".formatted(lastCode(email))).andExpect(status().isBadRequest());

        assertThat(student(email).isActivated()).isFalse();
        assertThat(student(other).isActivated()).isFalse();
    }

    @Test
    void sameCodeForTwoStudentsActivatesTheRightOne() throws Exception {
        String other = "other-" + email;
        register("Ines_600", email);
        register("Other", other);
        Token otherToken = tokenRepository.findByToken(lastCode(other)).orElseThrow();
        otherToken.setToken(lastCode(email));
        tokenRepository.save(otherToken);

        activate(email, lastCode(email)).andExpect(status().isOk());

        assertThat(student(email).isActivated()).isTrue();
        assertThat(student(other).isActivated()).isFalse();
    }

    @Test
    void codeStopsWorkingAfterFiveWrongTriesUntilANewOneIsSent() throws Exception {
        register("Ines_600", email);
        String code = lastCode(email);
        String wrong = (code.startsWith("0") ? "1" : "0") + code.substring(1);
        for (int i = 0; i < 5; i++) {
            activate(email, wrong).andExpect(status().isNotFound());
        }
        activate(email, code).andExpect(status().isNotFound());

        send("resend-activation?tenant=" + tenant.getSlug(), "{\"email\":\"%s\"}".formatted(email))
                .andExpect(status().isOk());
        activate(email, lastCode(email)).andExpect(status().isOk());
    }

    private User student(String address) {
        return userRepository.findByEmailIgnoreCaseAndTenant_Id(address, tenant.getId()).orElseThrow();
    }

    private String lastCode(String address) throws Exception {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendEmail(
                eq(address), any(), eq(EmailTemplateName.ACTIVATE_ACCOUNT), any(), code.capture(), any(), any());
        return code.getValue();
    }

    private ResultActions register(String username, String address) throws Exception {
        return send("register", """
                {"username":"%s","email":"%s","password":"password1"}""".formatted(username, address));
    }

    private ResultActions activate(String address, String code) throws Exception {
        return send("activate-account?tenant=" + tenant.getSlug(),
                "{\"email\":\"%s\",\"token\":\"%s\"}".formatted(address, code));
    }

    private ResultActions login() throws Exception {
        return send("login", "{\"email\":\"%s\",\"password\":\"password1\"}".formatted(email));
    }

    private ResultActions send(String path, String body) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/auth/" + path).header("X-Tenant-Slug", tenant.getSlug())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
