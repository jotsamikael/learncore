package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CurrentExamTest extends QuizTestSupport {

    private static final String WEEKLY = "\"sessionType\":\"WEEKLY\"";

    @Test
    void followsTheStudentFromStartToResult() throws Exception {
        Question mcq = newMcq(category, 1);
        Question written = newWritten(category);
        newWeeklyQuiz(MONDAY, mcq, written, newMcq(category, 0)); // the last one has no right option: never asked

        current(student).andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(startsWith("wq_")))
                .andExpect(jsonPath("$.weekStart").value(MONDAY.toString()))
                .andExpect(jsonPath("$.closesAt").value(MONDAY.plusDays(7) + "T00:00:00"))
                .andExpect(jsonPath("$.reviewAvailableAt").value(MONDAY.plusDays(8) + "T00:00:00"))
                .andExpect(jsonPath("$.durationMinutes").value(40))
                .andExpect(jsonPath("$.questionCount").value(2))
                .andExpect(jsonPath("$.questions").doesNotExist())
                .andExpect(jsonPath("$.myStatus").value("NOT_STARTED"))
                .andExpect(jsonPath("$.startedAt").isEmpty())
                .andExpect(jsonPath("$.sessionUuid").isEmpty());

        String uuid = uuidOf(start(WEEKLY));
        current(student).andExpect(jsonPath("$.myStatus").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.questionCount").value(2))
                .andExpect(jsonPath("$.startedAt").value(MONDAY + "T12:00:00"))
                .andExpect(jsonPath("$.sessionUuid").value(uuid));

        submit(uuid, choice(mcq, 0), text(written, "secret-42"));
        current(student).andExpect(jsonPath("$.myStatus").value("GRADED"))
                .andExpect(jsonPath("$.sessionUuid").value(uuid));
        current(newStudent(tenant)).andExpect(jsonPath("$.myStatus").value("NOT_STARTED"));
    }

    @Test
    void notFoundOutsideTheExamWeek() throws Exception {
        newWeeklyQuiz(MONDAY, newMcq(category, 1));
        todayIs(MONDAY.minusDays(1));
        current(student).andExpect(status().isNotFound());
        todayIs(MONDAY.plusDays(6));
        current(student).andExpect(status().isOk());
        todayIs(MONDAY.plusDays(7));
        current(student).andExpect(status().isNotFound());
    }

    @Test
    void notFoundWithoutUsableQuestionOrForAnotherTenant() throws Exception {
        newWeeklyQuiz(MONDAY, newMcq(category, 0));
        current(student).andExpect(status().isNotFound());

        Tenant other = newTenant();
        newWeeklyQuiz(MONDAY.minusDays(1), newMcq(category, 1));
        current(newStudent(other)).andExpect(status().isNotFound());
    }

    @Test
    void staffAreRefusedAndStudentsCannotReadTheStaffEndpoint() throws Exception {
        newWeeklyQuiz(MONDAY, newMcq(category, 1));
        Staff staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        current(staff).andExpect(status().isBadRequest());

        String uuid = weeklyQuizRepository.findByTenant_IdAndWeekStart(tenant.getId(), MONDAY).orElseThrow().getUuid();
        read(student, uuid).andExpect(status().isForbidden());
        mockMvc.perform(get(ApiPaths.BASE + "/weekly-quizzes/current")).andExpect(status().is4xxClientError());
    }

    private ResultActions current(User user) throws Exception {
        return read(user, "current");
    }

    private ResultActions read(User user, String path) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/weekly-quizzes/" + path)
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_READ)))));
    }
}
