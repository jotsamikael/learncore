package com.dodibo.learncore.auth;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.email.EmailService;
import com.dodibo.learncore.email.EmailTemplateName;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.StudentService;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.Token;
import com.dodibo.learncore.user.TokenRepository;
import com.dodibo.learncore.user.User;
import com.dodibo.learncore.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Confirming an email address and being blocked by an admin are two different things. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AccountActivationTest {

    private static final String EMAIL = "pending@test.local";
    private static final int LOCKED = 302;
    private static final int NOT_ACTIVATED = 303;

    @Autowired MockMvc mockMvc;
    @Autowired TenantRepository tenantRepository;
    @Autowired UserRepository userRepository;
    @Autowired StudentService studentService;
    @Autowired TokenRepository tokenRepository;
    @MockitoBean EmailService emailService;

    private Tenant tenant;

    @BeforeEach
    void registerStudent() throws Exception {
        String slug = "tenant-" + UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(Tenant.builder().slug(slug).name(slug).active(true).build());
        send("register", """
                {"firstname":"Test","lastname":"Student","username":"pending","email":"%s",
                 "password":"password1","dateOfBirth":"2000-01-01"}""".formatted(EMAIL))
                .andExpect(status().isAccepted());
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void resentCodeActivatesTheAccount() throws Exception {
        login().andExpect(status().isUnauthorized()).andExpect(jsonPath("$.businessErrorCode").value(NOT_ACTIVATED));

        resend().andExpect(status().isOk());
        activate(lastCode(2)).andExpect(status().isOk());

        login().andExpect(status().isOk());
        resend().andExpect(status().isBadRequest());
    }

    @Test
    void blockedStudentCannotUnblockThemselves() throws Exception {
        String code = lastCode(1);
        activate(code).andExpect(status().isOk());
        toggleAsAdmin();

        login().andExpect(status().isUnauthorized()).andExpect(jsonPath("$.businessErrorCode").value(LOCKED));
        resend().andExpect(status().isBadRequest());
        activate(code).andExpect(status().isBadRequest());
        assertThat(student().isAccountLocked()).isTrue();
    }

    @Test
    void activationCodeDoesNotLiftABlock() throws Exception {
        student().setAccountLocked(true);

        activate(lastCode(1)).andExpect(status().isOk());

        login().andExpect(status().isUnauthorized()).andExpect(jsonPath("$.businessErrorCode").value(LOCKED));
    }

    @Test
    void adminCanActivateAPendingStudentThenSuspendThem() throws Exception {
        toggleAsAdmin();
        login().andExpect(status().isOk());

        toggleAsAdmin();
        login().andExpect(status().isUnauthorized());

        toggleAsAdmin();
        assertThat(student().isAccountLocked()).isFalse();
        assertThat(student().isEnabled()).isTrue();
    }

    /** Not in a test transaction: the new code must really be committed although the request fails. */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void expiredCodeIsReplacedByAWorkingOne() throws Exception {
        String expired = lastCode(1);
        Token token = tokenRepository.findByToken(expired).orElseThrow();
        token.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        tokenRepository.save(token);

        activate(expired).andExpect(status().isBadRequest());
        activate(lastCode(2)).andExpect(status().isOk());

        login().andExpect(status().isOk());
    }

    @Test
    void blockingEndsAnOpenSessionImmediately() throws Exception {
        activate(lastCode(1)).andExpect(status().isOk());
        String session = login().andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(session, "$.accessToken");
        String refresh = "{\"refreshToken\":\"%s\"}".formatted(JsonPath.<String>read(session, "$.refreshToken"));
        viewPermissions(accessToken).andExpect(status().isOk());
        send("refresh", refresh).andExpect(status().isOk());

        toggleAsAdmin();

        viewPermissions(accessToken).andExpect(status().isUnauthorized());
        send("refresh", refresh).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(LOCKED));
    }

    private ResultActions viewPermissions(String accessToken) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/users/me/permissions").header("Authorization", "Bearer " + accessToken));
    }

    private User student() {
        return userRepository.findByEmailIgnoreCaseAndTenant_Id(EMAIL, tenant.getId()).orElseThrow();
    }

    private void toggleAsAdmin() {
        Staff admin = Staff.builder().tenant(tenant).activated(true).build();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                admin, null, AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_STUDENT_UPDATE)));
        studentService.activateDeactivate(student().getUuid());
        SecurityContextHolder.clearContext();
    }

    private String lastCode(int emailsSent) throws Exception {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailService, times(emailsSent)).sendEmail(
                eq(EMAIL), any(), eq(EmailTemplateName.ACTIVATE_ACCOUNT), any(), code.capture(), any(), any());
        return code.getValue();
    }

    private ResultActions login() throws Exception {
        return send("login", "{\"email\":\"%s\",\"password\":\"password1\"}".formatted(EMAIL));
    }

    private ResultActions resend() throws Exception {
        return send("resend-activation", "{\"email\":\"%s\"}".formatted(EMAIL));
    }

    private ResultActions activate(String code) throws Exception {
        return send("activate-account", "{\"email\":\"%s\",\"token\":\"%s\"}".formatted(EMAIL, code));
    }

    private ResultActions send(String path, String body) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/auth/" + path).header("X-Tenant-Slug", tenant.getSlug())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
