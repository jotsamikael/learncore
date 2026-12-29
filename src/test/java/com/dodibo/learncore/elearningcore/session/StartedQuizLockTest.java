package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Once a student has started a daily or weekly quiz, staff can no longer change its questions or its date. */
class StartedQuizLockTest extends QuizTestSupport {

    private static final String DAILY = "\"sessionType\":\"DAILY\"";
    private static final String WEEKLY = "\"sessionType\":\"WEEKLY\"";

    private Staff staff;
    private Question first;
    private Question second;
    private Question extra;

    @BeforeEach
    void createStaffAndQuestions() {
        staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        first = newMcq(category, 1);
        second = newMcq(category, 1);
        extra = newMcq(category, 1);
    }

    @Test
    void dailyQuizCanChangeUntilAStudentStartsIt() throws Exception {
        newDailyQuiz(MONDAY, first, second);
        DailyQuiz quiz = dailyQuizRepository.findByTenant_IdAndQuizDate(tenant.getId(), MONDAY).orElseThrow();
        Long assignment = dailyQuizQuestionRepository
                .findByDailyQuiz_IdAndQuestion_Id(quiz.getId(), first.getId()).orElseThrow().getId();

        // A training session does not lock it
        start("\"sessionType\":\"TRAINING\"").andExpect(status().isCreated());
        call(HttpMethod.PATCH, "/daily-quiz-questions/" + assignment, "{\"displayOrder\":2}").andExpect(status().isOk());
        call(HttpMethod.POST, "/daily-quiz-questions", assign("dailyQuizUuid", quiz.getUuid(), extra))
                .andExpect(status().is2xxSuccessful());

        start(DAILY).andExpect(status().isCreated()).andExpect(jsonPath("$.questions", hasSize(3)));

        Question late = newMcq(category, 1);
        locked(call(HttpMethod.POST, "/daily-quiz-questions", assign("dailyQuizUuid", quiz.getUuid(), late)));
        locked(call(HttpMethod.PATCH, "/daily-quiz-questions/" + assignment, "{\"displayOrder\":1}"));
        locked(call(HttpMethod.DELETE, "/daily-quiz-questions/" + assignment, null));
        locked(call(HttpMethod.PATCH, "/daily-quizzes/" + quiz.getUuid(), date("quizDate", MONDAY.plusDays(1))));
        call(HttpMethod.PATCH, "/daily-quizzes/" + quiz.getUuid(), date("quizDate", MONDAY)).andExpect(status().isOk());

        // The next student gets the same quiz
        start(newStudent(tenant), DAILY).andExpect(jsonPath("$.questions", hasSize(3)));
        assertThat(dailyQuizRepository.findById(quiz.getId()).orElseThrow().getQuizDate()).isEqualTo(MONDAY);
    }

    @Test
    void weeklyQuizCanChangeUntilAStudentStartsIt() throws Exception {
        newWeeklyQuiz(MONDAY, first, second);
        WeeklyQuiz quiz = weeklyQuizRepository.findByTenant_IdAndWeekStart(tenant.getId(), MONDAY).orElseThrow();
        Long assignment = weeklyQuizQuestionRepository
                .findByWeeklyQuiz_IdAndQuestion_Id(quiz.getId(), first.getId()).orElseThrow().getId();

        call(HttpMethod.POST, "/weekly-quiz-questions", assign("weeklyQuizUuid", quiz.getUuid(), extra))
                .andExpect(status().is2xxSuccessful());

        start(WEEKLY).andExpect(status().isCreated()).andExpect(jsonPath("$.questions", hasSize(3)));

        Question late = newMcq(category, 1);
        locked(call(HttpMethod.POST, "/weekly-quiz-questions", assign("weeklyQuizUuid", quiz.getUuid(), late)));
        locked(call(HttpMethod.PATCH, "/weekly-quiz-questions/" + assignment, "{\"displayOrder\":2}"));
        locked(call(HttpMethod.DELETE, "/weekly-quiz-questions/" + assignment, null));
        locked(call(HttpMethod.PATCH, "/weekly-quizzes/" + quiz.getUuid(), date("weekStart", MONDAY.plusDays(7))));
        call(HttpMethod.PATCH, "/weekly-quizzes/" + quiz.getUuid(), date("weekStart", MONDAY)).andExpect(status().isOk());

        start(newStudent(tenant), WEEKLY).andExpect(jsonPath("$.questions", hasSize(3)));
    }

    private static void locked(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("already started")));
    }

    private static String assign(String quizField, String quizUuid, Question question) {
        return "{\"%s\":\"%s\",\"questionUuid\":\"%s\"}".formatted(quizField, quizUuid, question.getUuid());
    }

    private static String date(String field, LocalDate date) {
        return "{\"%s\":\"%s\"}".formatted(field, date);
    }

    private ResultActions call(HttpMethod method, String path, String json) throws Exception {
        var call = request(method, ApiPaths.BASE + path)
                .with(authentication(new UsernamePasswordAuthenticationToken(staff, null,
                        AuthorityUtils.createAuthorityList(
                                PermissionCodes.TENANT_DAILY_QUIZ_CREATE, PermissionCodes.TENANT_DAILY_QUIZ_UPDATE,
                                PermissionCodes.TENANT_DAILY_QUIZ_DELETE, PermissionCodes.TENANT_WEEKLY_QUIZ_CREATE,
                                PermissionCodes.TENANT_WEEKLY_QUIZ_UPDATE, PermissionCodes.TENANT_WEEKLY_QUIZ_DELETE))));
        return mockMvc.perform(json == null ? call : call.contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
