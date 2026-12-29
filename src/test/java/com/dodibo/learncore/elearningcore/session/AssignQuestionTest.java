package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A question without a correct option cannot be added to a daily, weekly or lesson quiz. */
class AssignQuestionTest extends QuizTestSupport {

    private Staff staff;

    @BeforeEach
    void createStaff() {
        staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"daily-quiz", "weekly-quiz", "lesson"})
    void refusesAQuestionWithoutACorrectOption(String target) throws Exception {
        String uuid = newTarget(target);

        refused(assign(target, uuid, newMcq(category, 0)));
        refused(assign(target, uuid, questionRepository.save(question(category, QuestionType.TRUE_OR_FALSE).build())));

        // A deleted option does not count
        Question question = newMcq(category, 1);
        QuestionOption right = optionsOf(question).getFirst();
        right.setDeleted(true);
        right = optionRepository.save(right);
        refused(assign(target, uuid, question));

        // Once corrected, the same question is accepted
        right.setDeleted(false);
        optionRepository.save(right);
        assign(target, uuid, question).andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"daily-quiz", "weekly-quiz", "lesson"})
    void writtenQuestionsNeedNoOption(String target) throws Exception {
        assign(target, newTarget(target), newWritten(category)).andExpect(status().isCreated());
    }

    private String newTarget(String target) {
        return switch (target) {
            case "daily-quiz" -> {
                newDailyQuiz(MONDAY);
                yield dailyQuizRepository.findByTenant_IdAndQuizDate(tenant.getId(), MONDAY).orElseThrow().getUuid();
            }
            case "weekly-quiz" -> {
                newWeeklyQuiz(MONDAY);
                yield weeklyQuizRepository.findByTenant_IdAndWeekStart(tenant.getId(), MONDAY).orElseThrow().getUuid();
            }
            default -> newLesson(1, newMcq(category, 1)).getUuid();
        };
    }

    private static void refused(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("no correct option")));
    }

    private ResultActions assign(String target, String uuid, Question question) throws Exception {
        String field = switch (target) {
            case "daily-quiz" -> "dailyQuizUuid";
            case "weekly-quiz" -> "weeklyQuizUuid";
            default -> "lessonUuid";
        };
        return mockMvc.perform(post(ApiPaths.BASE + "/" + target + "-questions")
                .with(authentication(new UsernamePasswordAuthenticationToken(staff, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_DAILY_QUIZ_UPDATE,
                                PermissionCodes.TENANT_WEEKLY_QUIZ_UPDATE, PermissionCodes.TENANT_LESSON_UPDATE))))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"%s\":\"%s\",\"questionUuid\":\"%s\"}".formatted(field, uuid, question.getUuid())));
    }
}
