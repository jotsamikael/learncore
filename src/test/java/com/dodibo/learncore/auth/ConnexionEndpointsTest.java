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
import com.jayway.jsonpath.JsonPath;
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

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Signing in, and recovering a forgotten password.
 * Not transactional: a refused code must really be counted although the request fails.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConnexionEndpointsTest {

    private static final String OLD_PASSWORD = "password1";
    private static final String NEW_PASSWORD = "password2";

    @Autowired MockMvc mockMvc;
    @Autowired TenantRepository tenantRepository;
    @Autowired UserRepository userRepository;
    @Autowired TokenRepository tokenRepository;
    @MockitoBean EmailService emailService;

    private Tenant tenant;
    private String email;

    @BeforeEach
    void createStudent() throws Exception {
        tenant = newTenant();
        email = newStudent(tenant, "student-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local");
    }

    @Test
    void studentSignsInWithTheRightPasswordOnly() throws Exception {
        login(OLD_PASSWORD).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.firstname").value("Awa"));

        login("wrong-password").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(304));
    }

    /** For example a double tap on the login button. */
    @Test
    void signingInTwiceInTheSameSecondWorks() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(OLD_PASSWORD).andExpect(status().isOk());
        }
    }

    @Test
    void emailedCodeChangesThePasswordOnceAndEndsOpenSessions() throws Exception {
        String refreshToken = JsonPath.read(
                login(OLD_PASSWORD).andReturn().getResponse().getContentAsString(), "$.refreshToken");
        String code = requestCode(tenant, email);

        reset(email, code).andExpect(status().isOk());

        login(OLD_PASSWORD).andExpect(status().isUnauthorized());
        send("refresh", "{\"refreshToken\":\"%s\"}".formatted(refreshToken)).andExpect(status().isUnauthorized());
        login(NEW_PASSWORD).andExpect(status().isOk());
        reset(email, code).andExpect(status().isBadRequest());
    }

    @Test
    void unknownEmailLooksLikeAKnownOne() throws Exception {
        forgot(tenant, "nobody@test.local").andExpect(status().isOk());
        verify(emailService, never()).sendEmail(eq("nobody@test.local"), any(), any(), any(), any(), any(), any());

        String code = requestCode(tenant, email);
        String unknown = reset("nobody@test.local", code).andExpect(status().isNotFound())
                .andReturn().getResponse().getContentAsString();
        reset(email, wrong(code)).andExpect(status().isNotFound())
                .andExpect(result -> assertThat(
                        result.getResponse().getContentAsString()).isEqualTo(unknown));
    }

    @Test
    void codeWorksOnlyWithTheEmailItWasSentTo() throws Exception {
        String other = newStudent(tenant, "other-" + email);
        String code = requestCode(tenant, email);

        reset(other, code).andExpect(status().isNotFound());
        reset(null, code).andExpect(status().isBadRequest());

        login(OLD_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void sameCodeForTwoStudentsResetsTheRightOne() throws Exception {
        String other = newStudent(tenant, "other-" + email);
        String code = requestCode(tenant, email);
        Token otherToken = tokenRepository.findByToken(requestCode(tenant, other)).orElseThrow();
        otherToken.setToken(code);
        tokenRepository.save(otherToken);

        reset(email, code).andExpect(status().isOk());

        login(NEW_PASSWORD).andExpect(status().isOk());
        login(other, OLD_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void codeStopsWorkingAfterFiveWrongTries() throws Exception {
        String code = requestCode(tenant, email);
        for (int i = 0; i < 5; i++) {
            reset(email, wrong(code)).andExpect(status().isNotFound());
        }
        reset(email, code).andExpect(status().isNotFound());

        reset(email, requestCode(tenant, email)).andExpect(status().isOk());
    }

    @Test
    void expiredCodeIsRefused() throws Exception {
        String code = requestCode(tenant, email);
        Token token = tokenRepository.findByToken(code).orElseThrow();
        token.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        tokenRepository.save(token);

        reset(email, code).andExpect(status().isBadRequest());
        login(OLD_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void resetChangesOnlyTheAccountOfTheGivenTenant() throws Exception {
        Tenant otherTenant = newTenant();
        newStudent(otherTenant, email);
        requestCode(tenant, email);
        String otherCode = requestCode(otherTenant, email);

        reset(email, otherCode).andExpect(status().isNotFound());
        login(OLD_PASSWORD).andExpect(status().isOk());

        // Without a tenant, the code itself tells which of the two accounts is meant
        reset(null, email, otherCode).andExpect(status().isOk());
        login(OLD_PASSWORD).andExpect(status().isOk());
    }

    private Tenant newTenant() {
        String slug = "tenant-" + UUID.randomUUID().toString().substring(0, 8);
        return tenantRepository.save(Tenant.builder().slug(slug).name(slug).active(true).build());
    }

    private String newStudent(Tenant owner, String address) throws Exception {
        mockMvc.perform(post(ApiPaths.BASE + "/auth/register").header("X-Tenant-Slug", owner.getSlug())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstname":"Awa","lastname":"Diallo","username":"%s","email":"%s",
                         "password":"%s","dateOfBirth":"2000-01-01"}"""
                        .formatted(UUID.randomUUID(), address, OLD_PASSWORD))).andExpect(status().isAccepted());
        User student = userRepository.findByEmailIgnoreCaseAndTenant_Id(address, owner.getId()).orElseThrow();
        student.setActivated(true);
        userRepository.save(student);
        return address;
    }

    /** Asks for a reset code and returns the one that was emailed. */
    private String requestCode(Tenant owner, String address) throws Exception {
        forgot(owner, address).andExpect(status().isOk());
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendEmail(eq(address), any(), eq(EmailTemplateName.RESET_PASSWORD),
                contains(owner.getSlug()), code.capture(), any(), any());
        return code.getValue();
    }

    private static String wrong(String code) {
        return code.startsWith("0") ? "1" + code.substring(1) : "0" + code.substring(1);
    }

    private ResultActions login(String password) throws Exception {
        return login(email, password);
    }

    private ResultActions login(String address, String password) throws Exception {
        return send("login", "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(address, password));
    }

    private ResultActions forgot(Tenant owner, String address) throws Exception {
        return send("forgot-password?tenant=" + owner.getSlug(), "{\"email\":\"%s\"}".formatted(address));
    }

    private ResultActions reset(String address, String code) throws Exception {
        return reset(tenant, address, code);
    }

    private ResultActions reset(Tenant owner, String address, String code) throws Exception {
        String emailField = address == null ? "" : "\"email\":\"%s\",".formatted(address);
        return send("reset-password" + (owner == null ? "" : "?tenant=" + owner.getSlug()),
                "{%s\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(emailField, code, NEW_PASSWORD));
    }

    private ResultActions send(String path, String body) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/auth/" + path).header("X-Tenant-Slug", tenant.getSlug())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
