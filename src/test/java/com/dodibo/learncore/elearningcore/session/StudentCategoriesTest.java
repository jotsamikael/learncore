package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentCategoriesTest extends QuizTestSupport {

    private static final String TRAINING = "\"sessionType\":\"TRAINING\"";

    @Test
    void returnsTheSubjectsGroupedBySection() throws Exception {
        rename(category, "Tage Mage");
        Category verbal = named("Verbal", category);
        Category problems = named("Problems", category);
        named("Expression", verbal);
        named("Conditions", problems);
        named(" calcul", problems);
        Category deleted = named("Deleted", problems);
        deleted.setDeleted(true);
        categoryRepository.save(deleted);
        newCategory(newTenant(), null);

        categories().andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("calcul", "Conditions", "Expression")))
                .andExpect(jsonPath("$[*].sectionName", contains("Problems", "Problems", "Verbal")));
    }

    @Test
    void parentWithItsOwnLessonsIsListedToo() throws Exception {
        Category child = newCategory(tenant, category);
        newLesson(1, newMcq(category, 1));
        categories().andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath(of(category) + ".totalLessons").value(1))
                .andExpect(jsonPath(of(child) + ".totalLessons").value(0));
    }

    @Test
    void countsOnlyTheStudentsOwnCompletedLessons() throws Exception {
        Question question = newMcq(category, 1);
        Lesson first = newLesson(1, question);
        newLesson(2, question);
        Lesson deleted = newLesson(3, question);
        complete(first);
        deleted.setDeleted(true);
        lessonRepository.save(deleted);

        categories().andExpect(jsonPath("$[0].totalLessons").value(2))
                .andExpect(jsonPath("$[0].completedLessons").value(1));
        categories(newStudent(tenant)).andExpect(jsonPath("$[0].totalLessons").value(2))
                .andExpect(jsonPath("$[0].completedLessons").value(0));
    }

    @Test
    void mistakesMatchWhatTheMistakesTrainingDraws() throws Exception {
        Category child = newCategory(tenant, category);
        Question inParent = newMcq(category, 1);
        newLesson(1, inParent); // so that the parent is listed
        Question inChild = newMcq(child, 1);
        Question inExam = newMcq(child, 1);
        Question right = newMcq(child, 1);
        submit(uuidOf(start(TRAINING)),
                choice(inParent, 1), choice(inChild, 1), choice(inExam, 1), choice(right, 0));
        newWeeklyQuiz(MONDAY, inExam); // secret from now on

        categories().andExpect(jsonPath(of(category) + ".mistakesToReview").value(2))
                .andExpect(jsonPath(of(child) + ".mistakesToReview").value(1));
        startMistakes(category).andExpect(jsonPath("$.questions", hasSize(2)));
        String uuid = uuidOf(startMistakes(child).andExpect(jsonPath("$.questions", hasSize(1))));

        // Corrected: no longer a mistake
        submit(uuid, choice(inChild, 0));
        categories().andExpect(jsonPath(of(child) + ".mistakesToReview").value(0));
        startMistakes(child).andExpect(status().isNotFound());
        categories(newStudent(tenant)).andExpect(jsonPath(of(category) + ".mistakesToReview").value(0));
    }

    @Test
    void onlyStudentsCanReadThem() throws Exception {
        Staff staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        categories(staff).andExpect(status().isBadRequest());
        mockMvc.perform(get(ApiPaths.BASE + "/student/categories")).andExpect(status().is4xxClientError());
    }

    @Test
    void numberOfQueriesDoesNotDependOnTheNumberOfCategories() throws Exception {
        newLesson(1, newMcq(category, 1));
        long small = queries();
        for (int i = 0; i < 5; i++) {
            category = newCategory(tenant, newCategory(tenant, null));
            newLesson(1, newMcq(category, 1));
        }
        assertThat(queries()).isEqualTo(small);
    }

    private long queries() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        categories().andExpect(status().isOk());
        long queries = statistics.getPrepareStatementCount();
        statistics.setStatisticsEnabled(false);
        assertThat(queries).isPositive();
        return queries;
    }

    private Category named(String name, Category parent) {
        return rename(newCategory(tenant, parent), name);
    }

    private Category rename(Category target, String name) {
        target.setName(name);
        return categoryRepository.save(target);
    }

    private static String of(Category category) {
        return "$[?(@.uuid=='%s')]".formatted(category.getUuid());
    }

    private ResultActions startMistakes(Category of) throws Exception {
        return start(TRAINING + ",\"mode\":\"MISTAKES\",\"categoryUuid\":\"" + of.getUuid() + "\"");
    }

    private void complete(Lesson lesson) throws Exception {
        mockMvc.perform(post(ApiPaths.BASE + "/lesson-path/lessons/" + lesson.getUuid() + "/complete")
                .with(as(student, PermissionCodes.TENANT_LESSON_PROGRESS_UPDATE))).andExpect(status().isOk());
    }

    private ResultActions categories() throws Exception {
        return categories(student);
    }

    private ResultActions categories(User user) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/student/categories")
                .with(as(user, PermissionCodes.TENANT_LESSON_PATH_READ)));
    }

    private static RequestPostProcessor as(User user, String permission) {
        return authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permission)));
    }
}
