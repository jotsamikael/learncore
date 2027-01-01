package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Competencies sit inside a subject: they get their own level, and never replace the subject. */
class CompetencyTest extends QuizTestSupport {

    private static final String TRAINING = "\"sessionType\":\"TRAINING\"";

    private Staff staff;

    @BeforeEach
    void createStaff() {
        staff = newStaff(tenant);
    }

    // ---------- Staff ----------

    @Test
    void createsCompetenciesAndCountsTheirQuestions() throws Exception {
        String uuid = uuidOf(create("Pourcentages", category, true).andExpect(status().isCreated())
                .andExpect(jsonPath("$.competency").value(true))
                .andExpect(jsonPath("$.questionCount").value(0))
                .andExpect(jsonPath("$.parentUuid").value(category.getUuid())));
        create("Normal", category, null).andExpect(jsonPath("$.competency").value(false));
        newMcq(category, 1);
        Question deleted = newMcq(category, 1);
        deleted.setDeleted(true);
        questionRepository.save(deleted);
        Category competency = categoryRepository.findByUuidAndTenantId(uuid, tenant.getId()).orElseThrow();
        newMcq(competency, 1);
        newWritten(competency);

        json(staff, HttpMethod.GET, "/categories?parentUuid=" + category.getUuid(), null, PermissionCodes.TENANT_CATEGORY_READ)
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[?(@.uuid=='" + uuid + "')].questionCount").value(contains(2)));
        json(staff, HttpMethod.GET, "/categories/" + category.getUuid(), null, PermissionCodes.TENANT_CATEGORY_READ)
                .andExpect(jsonPath("$.questionCount").value(1));
    }

    @Test
    void editingWithoutTheFieldKeepsTheCompetency() throws Exception {
        Category competency = competency("Skill", category);
        update(competency, category, null).andExpect(status().isOk()).andExpect(jsonPath("$.competency").value(true));
        update(competency, null, null).andExpect(status().isBadRequest()); // it needs its subject
        update(competency, category, false).andExpect(jsonPath("$.competency").value(false));
        update(competency, category, true).andExpect(jsonPath("$.competency").value(true));
    }

    @Test
    void refusesImpossibleCompetencies() throws Exception {
        Category competency = competency("Skill", category);
        create("No subject", null, true).andExpect(status().isBadRequest());
        create("Child", competency, false).andExpect(status().isBadRequest());

        Category withChild = newCategory(tenant, category);
        newCategory(tenant, withChild);
        update(withChild, category, true).andExpect(status().isBadRequest());

        Category subject = category;
        category = newCategory(tenant, subject);
        newLesson(1, newMcq(category, 1));
        update(category, subject, true).andExpect(status().isBadRequest());

        json(staff, HttpMethod.POST, "/lessons", """
                {"categoryUuid":"%s","title":"T","content":"C","estimatedReadMinutes":5,"isPremium":false}"""
                .formatted(competency.getUuid()), PermissionCodes.TENANT_LESSON_CREATE)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Lessons belong to a subject, not to a competency"));
    }

    @Test
    void deletingNeverHidesQuestions() throws Exception {
        Category competency = competency("Skill", category);
        Question question = newMcq(competency, 1);
        delete(competency).andExpect(status().isBadRequest());
        delete(category).andExpect(status().isBadRequest());

        move(category, question).andExpect(status().isNoContent());
        delete(competency).andExpect(status().isNoContent());
        delete(category).andExpect(status().isNoContent());
    }

    @Test
    void movesQuestionsTogetherOrNotAtAll() throws Exception {
        Category competency = competency("Skill", category);
        Question first = newMcq(category, 1);
        Question second = newWritten(category);
        Question foreign = newMcq(newCategory(newTenant(), null), 1);

        move(competency, first, foreign).andExpect(status().isNotFound());
        assertThat(categoryOf(first)).isEqualTo(category.getId());
        move(foreign.getCategory(), first).andExpect(status().isNotFound());
        move(competency, first, second).andExpect(status().isNoContent());
        assertThat(categoryOf(first)).isEqualTo(competency.getId());
        assertThat(categoryOf(second)).isEqualTo(competency.getId());

        move(competency).andExpect(status().isBadRequest());
        String tooMany = IntStream.range(0, 101).mapToObj(i -> "\"qu-" + i + "\"").collect(Collectors.joining(","));
        moveJson(competency, tooMany).andExpect(status().isBadRequest());
        json(staff, HttpMethod.PATCH, "/questions/category", "{\"questionUuids\":[\"qu-1\"],\"categoryUuid\":\"ca-1\"}",
                PermissionCodes.TENANT_QUESTION_READ)
                .andExpect(status().isForbidden());
    }

    // ---------- Students ----------

    @Test
    void theSubjectStaysInTheApp() throws Exception {
        Category competency = competency("Skill", category);
        Question inSubject = newMcq(category, 1);
        Question inCompetency = newMcq(competency, 1);
        String session = uuidOf(start(TRAINING + ",\"categoryUuid\":\"" + category.getUuid() + "\"")
                .andExpect(jsonPath("$.questions", hasSize(2))));
        submit(session, choice(inSubject, 0), choice(inCompetency, 1));

        json(student, HttpMethod.GET, "/student/categories", null, PermissionCodes.TENANT_LESSON_PATH_READ)
                .andExpect(jsonPath("$[*].uuid").value(contains(category.getUuid())))
                .andExpect(jsonPath("$[0].mistakesToReview").value(1));
        json(student, HttpMethod.GET, "/student/profile", null, PermissionCodes.TENANT_SESSION_READ)
                .andExpect(jsonPath("$.mastery[*].categoryUuid").value(contains(category.getUuid())))
                .andExpect(jsonPath("$.mastery[0].answeredQuestions").value(2))
                .andExpect(jsonPath("$.mastery[0].percentage").value(50.0));
        json(student, HttpMethod.GET, "/quiz-sessions/" + session + "/result", null, PermissionCodes.TENANT_SESSION_READ)
                .andExpect(jsonPath("$.byCategory", hasSize(1)))
                .andExpect(jsonPath("$.byCategory[0].categoryUuid").value(category.getUuid()));
    }

    @Test
    void aSubCategoryThatIsNoCompetencyStaysSeparate() throws Exception {
        Category child = newCategory(tenant, category);
        statisticsRepository.save(statistics(newMcq(category, 1), 1, 1));
        statisticsRepository.save(statistics(newMcq(child, 1), 1, 1));
        json(student, HttpMethod.GET, "/student/profile", null, PermissionCodes.TENANT_SESSION_READ)
                .andExpect(jsonPath("$.mastery[*].categoryUuid")
                        .value(containsInAnyOrder(category.getUuid(), child.getUuid())));
    }

    @Test
    void questionsToReviewWaitForTheirDay() throws Exception {
        Category competency = competency("Skill", category);
        Question first = newMcq(category, 1);
        Question second = newMcq(competency, 1);
        submit(uuidOf(start(TRAINING)), choice(first, 0), choice(second, 1));
        toReview(0);
        todayIs(MONDAY.plusDays(1));
        toReview(2);
        newWeeklyQuiz(MONDAY, second); // secret from now on
        toReview(1);
    }

    @Test
    void trainingOnACompetencySuggestsTheNextLessonOfItsSubject() throws Exception {
        Category other = category;
        other.setName("A first by name");
        categoryRepository.save(other);
        newLesson(1, newMcq(other, 1));
        category = newCategory(tenant, null);
        newLesson(1, newMcq(category, 1));
        Category competency = competency("Skill", category);
        Question question = newMcq(competency, 1);
        submit(uuidOf(start(TRAINING + ",\"categoryUuid\":\"" + competency.getUuid() + "\"")), choice(question, 0));

        json(student, HttpMethod.GET, "/student/home", null, PermissionCodes.TENANT_SESSION_READ)
                .andExpect(jsonPath("$.todayLesson.categoryUuid").value(category.getUuid()));
    }

    @Test
    void levelsOfEachCompetency() throws Exception {
        category.setName(" Calcul ");
        category = categoryRepository.save(category);
        answered(competency("Half", category), 1, 1, 1, 0, 0, 0);            // 50 %
        answered(competency("Weak", category), 1, 1, 0, 0, 0);               // 40 %
        answered(competency("Strong", category), 2, 1, 3, 1, 0);             // 80 %
        answered(competency("Few", category), 0, 0, 0, 0);
        newMcq(competency("Another never answered", category), 1);
        competency("Empty", category);
        Category algebra = newCategory(tenant, null);
        algebra.setName("Algebra");
        categoryRepository.save(algebra);
        newMcq(competency("Sets", algebra), 1);
        newMcq(newCategory(tenant, category), 1); // not a competency
        Category foreign = newCategory(newTenant(), null);
        newMcq(competency("Foreign", foreign), 1);

        competencies(student).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].categoryName").value(contains("Algebra", "Calcul")))
                .andExpect(jsonPath("$[1].categoryUuid").value(category.getUuid()))
                .andExpect(jsonPath("$[1].competencies[*].name")
                        .value(contains("Weak", "Half", "Strong", "Another never answered", "Few")))
                .andExpect(jsonPath("$[1].competencies[*].status")
                        .value(contains("TO_WORK", "CONSOLIDATE", "MASTERED", "UNKNOWN", "UNKNOWN")))
                .andExpect(jsonPath("$[1].competencies[*].percentage").value(contains(40.0, 50.0, 80.0, null, null)))
                .andExpect(jsonPath("$[1].competencies[*].answeredQuestions").value(contains(5, 6, 5, 0, 4)));
        competencies(newStudent(tenant)).andExpect(jsonPath("$[1].competencies[0].status").value("UNKNOWN"));
        competencies(staff).andExpect(status().isBadRequest());

        category.setDeleted(true);
        categoryRepository.save(category);
        competencies(student).andExpect(jsonPath("$[*].categoryName").value(contains("Algebra")));
    }

    @Test
    void numberOfQueriesDoesNotDependOnTheNumberOfCompetencies() throws Exception {
        newMcq(competency("One", category), 1);
        long small = queries();
        for (int i = 0; i < 6; i++) {
            newMcq(competency("Skill " + i, newCategory(tenant, null)), 1);
        }
        assertThat(queries()).isEqualTo(small);
    }

    private long queries() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        competencies(student).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    private void toReview(int expected) throws Exception {
        json(student, HttpMethod.GET, "/student/categories", null, PermissionCodes.TENANT_LESSON_PATH_READ)
                .andExpect(jsonPath("$[0].questionsToReview").value(expected));
    }

    private Category competency(String name, Category subject) {
        return categoryRepository.save(Category.builder().tenant(subject.getTenant()).parent(subject).name(name)
                .slug("skill-" + UUID.randomUUID()).competency(true).build());
    }

    /** One question per number: how many right answers in a row, 0 when the last one was wrong. */
    private void answered(Category owner, int... repetitions) {
        for (int rightInARow : repetitions) {
            statisticsRepository.save(statistics(newMcq(owner, 1), 4, rightInARow));
        }
    }

    private Long categoryOf(Question question) {
        return questionRepository.findById(question.getId()).orElseThrow().getCategory().getId();
    }

    private Staff newStaff(Tenant owner) {
        return userRepository.save(Staff.builder().tenant(owner).firstname("A").lastname("B")
                .email(UUID.randomUUID() + "@test.local").password("x").roles(List.of()).build());
    }

    private ResultActions competencies(User user) throws Exception {
        return json(user, HttpMethod.GET, "/student/competencies", null, PermissionCodes.TENANT_SESSION_READ);
    }

    private ResultActions create(String name, Category parent, Boolean competency) throws Exception {
        return form(HttpMethod.POST, "/categories", name, UUID.randomUUID().toString(), parent, competency,
                PermissionCodes.TENANT_CATEGORY_CREATE);
    }

    private ResultActions update(Category target, Category parent, Boolean competency) throws Exception {
        return form(HttpMethod.PATCH, "/categories/" + target.getUuid(), target.getName(), target.getSlug(), parent,
                competency, PermissionCodes.TENANT_CATEGORY_UPDATE);
    }

    private ResultActions delete(Category target) throws Exception {
        return json(staff, HttpMethod.DELETE, "/categories/" + target.getUuid(), null,
                PermissionCodes.TENANT_CATEGORY_DELETE);
    }

    private ResultActions move(Category target, Question... questions) throws Exception {
        return moveJson(target, Arrays.stream(questions).map(q -> "\"" + q.getUuid() + "\"")
                .collect(Collectors.joining(",")));
    }

    private ResultActions moveJson(Category target, String uuids) throws Exception {
        return json(staff, HttpMethod.PATCH, "/questions/category",
                "{\"questionUuids\":[" + uuids + "],\"categoryUuid\":\"" + target.getUuid() + "\"}",
                PermissionCodes.TENANT_QUESTION_UPDATE);
    }

    private ResultActions form(HttpMethod method, String path, String name, String slug, Category parent,
                               Boolean competency, String permission) throws Exception {
        MockMultipartHttpServletRequestBuilder form = multipart(method, ApiPaths.BASE + path)
                .param("name", name).param("slug", slug).param("description", "d");
        if (parent != null) {
            form.param("parentUuid", parent.getUuid());
        }
        if (competency != null) {
            form.param("competency", competency.toString());
        }
        return send(form, staff, permission);
    }

    private ResultActions json(User user, HttpMethod method, String path, String json, String permission)
            throws Exception {
        var request = request(method, ApiPaths.BASE + path);
        return send(json == null ? request : request.contentType(MediaType.APPLICATION_JSON).content(json),
                user, permission);
    }

    private ResultActions send(AbstractMockHttpServletRequestBuilder<?> request, User user, String permission)
            throws Exception {
        return mockMvc.perform(request.with(authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permission)))));
    }
}
