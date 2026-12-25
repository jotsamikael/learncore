package com.dodibo.learncore.auth;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.email.EmailService;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.User;
import com.dodibo.learncore.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * What the mobile app calls when it opens: load the tenant, then resume the saved session.
 * Not transactional, so that each request loads its data from the database as in production.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SplashEndpointsTest {

    private static final int LOCKED = 302;
    private static final int BAD_CREDENTIALS = 304;

    @Autowired MockMvc mockMvc;
    @Autowired TenantRepository tenantRepository;
    @Autowired UserRepository userRepository;
    @MockitoBean EmailService emailService;

    private Tenant tenant;
    private String refreshToken;

    @BeforeEach
    void signInStudent() throws Exception {
        String slug = "tenant-" + UUID.randomUUID().toString().substring(0, 8);
        tenant = tenantRepository.save(Tenant.builder().slug(slug).name("Prep School").active(true).build());
        send("register", """
                {"firstname":"Awa","lastname":"Diallo","username":"awa","email":"awa@test.local",
                 "password":"password1","dateOfBirth":"2000-01-01"}""").andExpect(status().isAccepted());
        User student = userRepository.findByEmailIgnoreCaseAndTenant_Id("awa@test.local", tenant.getId()).orElseThrow();
        student.setActivated(true);
        userRepository.save(student);

        String session = send("login", "{\"email\":\"awa@test.local\",\"password\":\"password1\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        refreshToken = JsonPath.read(session, "$.refreshToken");
    }

    @Test
    void tenantIsReadableWithoutSigningIn() throws Exception {
        loadTenant(tenant.getSlug()).andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(tenant.getUuid()))
                .andExpect(jsonPath("$.name").value("Prep School"));
    }

    @Test
    void unknownOrSuspendedTenantIsNotFound() throws Exception {
        loadTenant("no-such-tenant").andExpect(status().isNotFound());

        suspendTenant();
        loadTenant(tenant.getSlug()).andExpect(status().isNotFound());
    }

    @Test
    void refreshReturnsTheSameProfileAsLogin() throws Exception {
        refresh(refreshToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").value(refreshToken))
                .andExpect(jsonPath("$.firstname").value("Awa"))
                .andExpect(jsonPath("$.lastname").value("Diallo"))
                .andExpect(jsonPath("$.tenantUuid").value(tenant.getUuid()))
                .andExpect(jsonPath("$.roles[0]").value("STUDENT"));
    }

    @Test
    void studentOfASuspendedTenantCannotResume() throws Exception {
        suspendTenant();

        refresh(refreshToken).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(LOCKED));
    }

    @Test
    void loggedOutOrUnknownTokenIsRefused() throws Exception {
        refresh("not-a-token").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(BAD_CREDENTIALS));

        send("logout", body(refreshToken)).andExpect(status().is2xxSuccessful());
        refresh(refreshToken).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.businessErrorCode").value(BAD_CREDENTIALS));
    }

    private void suspendTenant() {
        tenant.setActive(false);
        tenant = tenantRepository.save(tenant);
    }

    private ResultActions loadTenant(String slug) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/tenants/public/" + slug));
    }

    private ResultActions refresh(String token) throws Exception {
        return send("refresh", body(token));
    }

    private static String body(String token) {
        return "{\"refreshToken\":\"%s\"}".formatted(token);
    }

    private ResultActions send(String path, String body) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/auth/" + path).header("X-Tenant-Slug", tenant.getSlug())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
