package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.role.RoleNames;
import com.dodibo.learncore.role.RoleRepository;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The staff manage the games of their own tenant, and students see the changes. */
class AdminMiniGameTest extends QuizTestSupport {

    private static final String ADMIN = "/admin/mini-games";
    private static final String SUMS = """
            {"name":" Sums ","type":"CALCULATION","durationSeconds":60,
             "calculation":{"operations":["DIVISION","ADDITION","DIVISION"],"maxNumber":20}}""";

    @Autowired RoleRepository roleRepository;

    private Staff staff;

    @BeforeEach
    void createStaff() {
        staff = newStaff(tenant);
    }

    @Test
    void createsGamesThatStudentsSeeInOrder() throws Exception {
        newMcq(category, 1);
        create(SUMS).andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").value(startsWith("mg_")))
                .andExpect(jsonPath("$.name").value("Sums"))
                .andExpect(jsonPath("$.displayOrder").value(0))
                .andExpect(jsonPath("$.speedQuiz").isEmpty())
                .andExpect(jsonPath("$.calculation.operations").value(contains("ADDITION", "DIVISION")))
                .andExpect(jsonPath("$.calculation.maxNumber").value(20));
        create(speedQuiz("Logic", category.getUuid())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.displayOrder").value(1)) // last
                .andExpect(jsonPath("$.speedQuiz.categoryUuid").value(category.getUuid()))
                .andExpect(jsonPath("$.calculation").isEmpty());
        // Without any question, staff see the game but students do not
        create(speedQuiz("Empty", newCategory(tenant, null).getUuid())).andExpect(status().isCreated());

        send(HttpMethod.GET, ADMIN, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(contains("Sums", "Logic", "Empty")));
        studentGames().andExpect(jsonPath("$[*].name").value(contains("Sums", "Logic")));
    }

    @Test
    void updatesAndWithdrawsAGame() throws Exception {
        String uuid = uuidOf(create(speedQuiz("Logic", category.getUuid())));

        // Without displayOrder the place is kept; without categoryUuid the questions come from every category
        send(HttpMethod.PATCH, ADMIN + "/" + uuid, """
                {"name":"All","durationSeconds":90,"speedQuiz":{}}""").andExpect(status().isOk());
        send(HttpMethod.GET, ADMIN + "/" + uuid, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("All"))
                .andExpect(jsonPath("$.durationSeconds").value(90))
                .andExpect(jsonPath("$.displayOrder").value(0))
                .andExpect(jsonPath("$.speedQuiz.categoryUuid").isEmpty());
        send(HttpMethod.PATCH, ADMIN + "/" + uuid, """
                {"name":"All","durationSeconds":90,"displayOrder":7,"speedQuiz":{}}""")
                .andExpect(jsonPath("$.displayOrder").value(7));

        // Forgetting the settings, or sending those of another type, changes nothing
        send(HttpMethod.PATCH, ADMIN + "/" + uuid, """
                {"name":"Bad","durationSeconds":90}""").andExpect(status().isBadRequest());
        send(HttpMethod.PATCH, ADMIN + "/" + uuid, """
                {"name":"Bad","durationSeconds":90,"calculation":{"operations":["ADDITION"],"maxNumber":9}}""")
                .andExpect(status().isBadRequest());
        send(HttpMethod.GET, ADMIN + "/" + uuid, null).andExpect(jsonPath("$.name").value("All"));

        send(HttpMethod.DELETE, ADMIN + "/" + uuid, null).andExpect(status().isNoContent());
        send(HttpMethod.GET, ADMIN + "/" + uuid, null).andExpect(status().isNotFound());
        send(HttpMethod.GET, ADMIN, null).andExpect(jsonPath("$.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{'name':'x','type':'PUZZLE','durationSeconds':60}",
            "{'name':'x','type':'SPEED_QUIZ','durationSeconds':60}",
            "{'name':'x','type':'SPEED_QUIZ','durationSeconds':9,'speedQuiz':{}}",
            "{'name':'x','type':'SPEED_QUIZ','durationSeconds':3601,'speedQuiz':{}}",
            "{'name':'x','type':'CALCULATION','durationSeconds':60,'speedQuiz':{}}",
            "{'name':'x','type':'CALCULATION','durationSeconds':60,'calculation':{'operations':[],'maxNumber':20}}",
            "{'name':'x','type':'CALCULATION','durationSeconds':60,'calculation':{'operations':[null],'maxNumber':20}}",
            "{'name':'x','type':'CALCULATION','durationSeconds':60,'calculation':{'operations':['ADDITION'],'maxNumber':1}}",
            "{'name':'x','type':'CALCULATION','durationSeconds':60,'speedQuiz':{},"
                    + "'calculation':{'operations':['ADDITION'],'maxNumber':20}}"
    })
    void refusesInvalidGames(String body) throws Exception {
        create(body.replace('\'', '"')).andExpect(status().isBadRequest());
        send(HttpMethod.GET, ADMIN, null).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void namesTheNestedField() throws Exception {
        create("""
                {"name":"x","type":"CALCULATION","durationSeconds":60,"calculation":{"operations":["ADDITION"]}}""")
                .andExpect(jsonPath("$.validationErrors").value(hasItem(startsWith("calculation.maxNumber: "))));
    }

    @Test
    void eachTenantManagesItsOwnGames() throws Exception {
        String uuid = uuidOf(create(SUMS));
        Tenant otherTenant = newTenant();
        Category otherCategory = newCategory(otherTenant, null);
        create(speedQuiz("x", otherCategory.getUuid())).andExpect(status().isNotFound());

        staff = newStaff(otherTenant);
        send(HttpMethod.GET, ADMIN, null).andExpect(jsonPath("$.length()").value(0));
        send(HttpMethod.GET, ADMIN + "/" + uuid, null).andExpect(status().isNotFound());
        send(HttpMethod.PATCH, ADMIN + "/" + uuid, """
                {"name":"x","durationSeconds":60,"calculation":{"operations":["ADDITION"],"maxNumber":9}}""")
                .andExpect(status().isNotFound());
        send(HttpMethod.DELETE, ADMIN + "/" + uuid, null).andExpect(status().isNotFound());
    }

    /** With the permissions the roles really receive at startup. */
    @Test
    void onlyAdminsAndCourseEditorsManageGames() throws Exception {
        for (String role : List.of(RoleNames.TENANT_ADMIN, RoleNames.COURSE_EDITOR)) {
            sendAs(staff, role, HttpMethod.POST, SUMS).andExpect(status().isCreated());
            sendAs(staff, role, HttpMethod.GET, null).andExpect(status().isOk());
        }
        sendAs(staff, RoleNames.QUESTION_EDITOR, HttpMethod.POST, SUMS).andExpect(status().isForbidden());
        sendAs(student, RoleNames.STUDENT, HttpMethod.POST, SUMS).andExpect(status().isForbidden());
        sendAs(student, RoleNames.STUDENT, HttpMethod.GET, null).andExpect(status().isForbidden());
    }

    private ResultActions sendAs(User user, String role, HttpMethod method, String body) throws Exception {
        List<String> permissions = roleRepository.findByNameAndTenantIsNull(role).orElseThrow()
                .getPermissions().stream().map(permission -> permission.getCode()).toList();
        return perform(user, method, ADMIN, body, permissions.toArray(String[]::new));
    }

    private Staff newStaff(Tenant owner) {
        return userRepository.save(Staff.builder().tenant(owner).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
    }

    private static String speedQuiz(String name, String categoryUuid) {
        return """
                {"name":"%s","type":"SPEED_QUIZ","durationSeconds":120,"speedQuiz":{"categoryUuid":"%s"}}"""
                .formatted(name, categoryUuid);
    }

    private ResultActions create(String body) throws Exception {
        return send(HttpMethod.POST, ADMIN, body);
    }

    private ResultActions studentGames() throws Exception {
        return perform(student, HttpMethod.GET, "/mini-games", null, PermissionCodes.TENANT_SESSION_READ);
    }

    private ResultActions send(HttpMethod method, String path, String body) throws Exception {
        return perform(staff, method, path, body,
                PermissionCodes.TENANT_MINI_GAME_READ, PermissionCodes.TENANT_MINI_GAME_CREATE,
                PermissionCodes.TENANT_MINI_GAME_UPDATE, PermissionCodes.TENANT_MINI_GAME_DELETE);
    }

    private ResultActions perform(User user, HttpMethod method, String path, String body, String... permissions)
            throws Exception {
        MockHttpServletRequestBuilder request = request(method, ApiPaths.BASE + path)
                .with(authentication(new UsernamePasswordAuthenticationToken(
                        user, null, AuthorityUtils.createAuthorityList(permissions))));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }
}
