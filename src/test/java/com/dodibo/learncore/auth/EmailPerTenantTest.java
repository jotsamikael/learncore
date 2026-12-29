package com.dodibo.learncore.auth;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.email.EmailSender;
import com.dodibo.learncore.email.EmailService;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.User;
import com.dodibo.learncore.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The same email can be used in several tenants, but only once in each. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EmailPerTenantTest {

    private static final String EMAIL = "shared@test.local";

    @Autowired MockMvc mockMvc;
    @Autowired TenantRepository tenantRepository;
    @Autowired UserRepository userRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @MockitoBean EmailService emailService;

    private Tenant first;
    private Tenant second;

    @BeforeEach
    void createTenants() {
        first = newTenant();
        second = newTenant();
    }

    @Test
    void studentCanRegisterWithTheSameEmailInAnotherTenantOnly() throws Exception {
        register(first, "one").andExpect(status().isAccepted());
        register(second, "one").andExpect(status().isAccepted());
        register(first, "two").andExpect(status().isBadRequest());

        assertThat(userRepository.findAllByEmailIgnoreCase(EMAIL)).hasSize(2);
    }

    @Test
    void studentLoginOpensTheAccountOfTheRequestedTenant() throws Exception {
        register(first, "one");
        register(second, "one");
        for (User user : userRepository.findAllByEmailIgnoreCase(EMAIL)) {
            user.setActivated(true);
        }
        userRepository.flush();

        for (Tenant tenant : List.of(first, second)) {
            mockMvc.perform(post(ApiPaths.BASE + "/auth/login").header("X-Tenant-Slug", tenant.getSlug())
                            .contentType(MediaType.APPLICATION_JSON).content(credentials("password1")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.tenantUuid").value(tenant.getUuid()));
        }
    }

    @Test
    void databaseRejectsTheSameEmailTwiceInOneTenant() {
        newStaff(first, "password1");
        assertThatThrownBy(() -> newStaff(first, "password1")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void differentPasswordsIdentifyTheStaffAccount() throws Exception {
        newStaff(first, "password1");
        newStaff(second, "password2");

        staffLogin("password2", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantUuid").value(second.getUuid()));
    }

    @Test
    void sameStaffPasswordAsksWhichTenant() throws Exception {
        newStaff(first, "password1");
        newStaff(second, "password1");
        newStaff(null, "password1");

        staffLogin("password1", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.businessErrorCode").value(413))
                .andExpect(jsonPath("$.tenants['" + first.getSlug() + "']").value(first.getName()))
                .andExpect(jsonPath("$.tenants['" + second.getSlug() + "']").value(second.getName()))
                .andExpect(jsonPath("$.tenants['@platform']").exists());

        staffLogin("password1", second.getSlug()).andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantUuid").value(second.getUuid()));
        staffLogin("password1", "@platform").andExpect(status().isOk())
                .andExpect(jsonPath("$.tenantUuid").doesNotExist());
    }

    @Test
    void wrongPasswordRevealsNoTenant() throws Exception {
        newStaff(first, "password1");
        newStaff(second, "password1");

        staffLogin("wrong-password", null).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.tenants").doesNotExist());
        staffLogin("wrong-password", first.getSlug()).andExpect(status().isUnauthorized());
    }

    @Test
    void forgotPasswordCoversEveryAccountOrOnlyTheGivenTenant() throws Exception {
        newStaff(first, "password1");
        newStaff(second, "password1");

        forgotPassword(null).andExpect(status().isOk());
        verifyResetEmails(first, 1);
        verifyResetEmails(second, 1);

        forgotPassword(second.getSlug()).andExpect(status().isOk());
        verifyResetEmails(first, 1);
        verifyResetEmails(second, 2);
    }

    private void verifyResetEmails(Tenant tenant, int count) throws Exception {
        verify(emailService, times(count)).sendEmail(eq(EMAIL), any(), any(),
                contains("?tenant=" + tenant.getSlug()), any(), contains(tenant.getName()),
                eq(EmailSender.of(tenant)));
    }

    private ResultActions register(Tenant tenant, String username) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/auth/register").header("X-Tenant-Slug", tenant.getSlug())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"firstname":"Test","lastname":"Student","username":"%s","email":"%s",
                         "password":"password1","dateOfBirth":"2000-01-01"}""".formatted(username, EMAIL)));
    }

    private ResultActions staffLogin(String password, String tenant) throws Exception {
        var request = post(ApiPaths.BASE + "/auth/staff/login")
                .contentType(MediaType.APPLICATION_JSON).content(credentials(password));
        return mockMvc.perform(tenant == null ? request : request.queryParam("tenant", tenant));
    }

    private ResultActions forgotPassword(String tenant) throws Exception {
        var request = post(ApiPaths.BASE + "/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + EMAIL + "\"}");
        return mockMvc.perform(tenant == null ? request : request.queryParam("tenant", tenant));
    }

    private static String credentials(String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, password);
    }

    private void newStaff(Tenant tenant, String password) {
        userRepository.saveAndFlush(Staff.builder()
                .tenant(tenant).firstname("Test").lastname("Staff").email(EMAIL)
                .password(passwordEncoder.encode(password)).roles(List.of()).activated(true).build());
    }

    private Tenant newTenant() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        return tenantRepository.save(Tenant.builder().slug("tenant-" + suffix).name("Tenant " + suffix).active(true).build());
    }
}
