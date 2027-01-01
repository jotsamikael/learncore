package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.student.Student;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StartingTestTest extends QuizTestSupport {

    private static final String DIAGNOSTIC = "\"sessionType\":\"DIAGNOSTIC\"";

    @Test
    void asksFourQuestionsOfEachSubject() throws Exception {
        name(category, "Calcul");
        Category competency = categoryRepository.save(Category.builder().tenant(tenant).parent(category)
                .name("Skill").slug("skill-" + UUID.randomUUID()).competency(true).build());
        Category logic = name(newCategory(tenant, null), "Logique");
        for (int i = 0; i < 3; i++) {
            newMcq(category, 1);
            newMcq(competency, 1);
        }
        newMcq(logic, 1);

        List<String> subjects = JsonPath.read(start(DIAGNOSTIC).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionType").value("DIAGNOSTIC"))
                .andExpect(jsonPath("$.timeLimitSeconds").isEmpty())
                .andExpect(jsonPath("$.questions", hasSize(5)))
                .andExpect(jsonPath("$.questions[*].correction").value(everyItem(nullValue())))
                .andReturn().getResponse().getContentAsString(), "$.questions[*].categoryUuid");
        assertThat(subjects.subList(0, 4)).isSubsetOf(category.getUuid(), competency.getUuid());
        assertThat(subjects.get(4)).isEqualTo(logic.getUuid());
    }

    @Test
    void leavesOutWhatItCannotAsk() throws Exception {
        Question good = newMcq(category, 1);
        newWritten(category);
        newMcq(category, 0);
        newWeeklyQuiz(MONDAY, newMcq(category, 1));
        newMcq(newCategory(newTenant(), null), 1);
        Category deleted = newCategory(tenant, null);
        newMcq(deleted, 1);
        deleted.setDeleted(true);
        categoryRepository.save(deleted);

        start(DIAGNOSTIC).andExpect(jsonPath("$.questions[*].uuid", contains(good.getUuid())));
    }

    @Test
    void staysShortWithManySubjects() throws Exception {
        for (int i = 0; i < 25; i++) {
            Category subject = newCategory(tenant, null);
            for (int j = 0; j < 4; j++) {
                newMcq(subject, 1);
            }
        }
        start(DIAGNOSTIC).andExpect(jsonPath("$.questions", hasSize(50))); // 2 each
    }

    @Test
    void isTakenOnceAndGivesTheScoreOfEachSubject() throws Exception {
        home(student).andExpect(jsonPath("$.diagnosticStatus").isEmpty()); // no question yet
        start(DIAGNOSTIC).andExpect(status().isNotFound());

        name(category, "Calcul");
        Category logic = name(newCategory(tenant, null), "Logique");
        Question right = newMcq(category, 1);
        Question wrong = newMcq(logic, 1);
        home(student).andExpect(jsonPath("$.diagnosticStatus").value("NOT_STARTED"));

        String uuid = uuidOf(start(DIAGNOSTIC));
        home(student).andExpect(jsonPath("$.diagnosticStatus").value("IN_PROGRESS"));
        read(student, "/quiz-sessions/" + uuid + "/review").andExpect(status().isBadRequest());
        newMcq(category, 1);
        start(DIAGNOSTIC).andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").value(uuid))
                .andExpect(jsonPath("$.questions[*].uuid", contains(right.getUuid(), wrong.getUuid())))
                .andExpect(jsonPath("$.questions[*].correction").value(everyItem(nullValue())));

        submit(uuid, choice(right, 0), choice(wrong, 1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.xpEarned").value(2)); // no bonus
        home(student).andExpect(jsonPath("$.diagnosticStatus").value("GRADED"))
                .andExpect(jsonPath("$.lastActivity.sessionType").value("DIAGNOSTIC"));
        read(student, "/quiz-sessions/" + uuid + "/result").andExpect(status().isOk())
                .andExpect(jsonPath("$.rank").isEmpty())
                .andExpect(jsonPath("$.participants").isEmpty())
                .andExpect(jsonPath("$.byCategory[*].categoryName", contains("Calcul", "Logique")))
                .andExpect(jsonPath("$.byCategory[*].correctAnswers", contains(1, 0)));
        read(student, "/quiz-sessions/" + uuid + "/review").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].question.correction.correctOptionUuids", hasSize(1)));

        start(DIAGNOSTIC).andExpect(jsonPath("$.uuid").value(uuid)).andExpect(jsonPath("$.status").value("GRADED"));
        home(newStudent(tenant)).andExpect(jsonPath("$.diagnosticStatus").value("NOT_STARTED"));
    }

    private Category name(Category target, String name) {
        target.setName(name);
        return categoryRepository.save(target);
    }

    private ResultActions home(Student user) throws Exception {
        return read(user, "/student/home");
    }

    private ResultActions read(Student user, String path) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + path).with(authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_READ)))));
    }
}
