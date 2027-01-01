package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatistics;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.programme.DailyProgrammeRepository;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.StudentDataEraser;
import com.dodibo.learncore.user.User;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DailyProgrammeTest extends QuizTestSupport {

    private static final String TRAINING = "\"sessionType\":\"TRAINING\"";

    @Autowired DailyProgrammeRepository programmeRepository;
    @Autowired StudentDataEraser studentDataEraser;
    @Autowired TransactionTemplate transactionTemplate;

    // ---- What it contains ----

    @Test
    void containsTheFourStepsInOrder() throws Exception {
        goal(60);
        Category competency = competency("Skill");
        answered(competency, 1, 1, 0, 0, 0); // 40 %
        due(newMcq(category, 1));
        due(newMcq(category, 1));
        Lesson lesson = lesson(6);
        newDailyQuiz(MONDAY, questions(10));

        today().andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(MONDAY.toString()))
                .andExpect(jsonPath("$.daysLeft").value(18))
                .andExpect(jsonPath("$.targetScore").value(400))
                .andExpect(jsonPath("$.items[*].type", contains("REVIEW", "COMPETENCY", "LESSON", "DAILY_QUIZ")))
                .andExpect(jsonPath("$.items[*].minutes", contains(3, 7, 6, 13)))
                .andExpect(jsonPath("$.items[*].questionCount", contains(2, 5, null, 10)))
                .andExpect(jsonPath("$.items[*].reason", contains("DUE", "WEAKEST", null, null)))
                .andExpect(jsonPath("$.items[*].title", contains(null, "Skill", "Lesson", null)))
                .andExpect(jsonPath("$.items[*].targetUuid",
                        contains(null, competency.getUuid(), lesson.getUuid(), null)))
                .andExpect(jsonPath("$.items[*].done", contains(false, false, false, false)))
                .andExpect(jsonPath("$.remainingMinutes").value(29));
        home().andExpect(jsonPath("$.programme.totalItems").value(4))
                .andExpect(jsonPath("$.programme.doneItems").value(0))
                .andExpect(jsonPath("$.programme.remainingMinutes").value(29));
    }

    @Test
    void staysCloseToTheDailyTime() throws Exception {
        Category competency = competency("Skill");
        answered(competency, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        for (int i = 0; i < 12; i++) {
            due(newMcq(category, 1));
        }
        lesson(6);
        newDailyQuiz(MONDAY, questions(10));

        // 30 minutes without a goal: the lesson may go a little over, the daily quiz has no room
        today().andExpect(jsonPath("$.items[*].type", contains("REVIEW", "COMPETENCY", "LESSON")))
                .andExpect(jsonPath("$.items[*].minutes", contains(13, 13, 6)));
        goal(15);
        today().andExpect(jsonPath("$.items[*].type", contains("REVIEW", "COMPETENCY")))
                .andExpect(jsonPath("$.items[*].questionCount", contains(10, 5)))
                .andExpect(jsonPath("$.items[*].minutes", contains(13, 7)));
        goal(60);
        today().andExpect(jsonPath("$.items", hasSize(4)));
    }

    @Test
    void aLongLessonIsBetterThanAnEmptyDay() throws Exception {
        today().andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.daysLeft").isEmpty()).andExpect(jsonPath("$.remainingMinutes").value(0));
        home().andExpect(jsonPath("$.programme.totalItems").value(0));
        lesson(90); // the empty programme was not kept
        today().andExpect(jsonPath("$.items[*].minutes", contains(90)));
    }

    @Test
    void choosesTheWeakestCompetencyOrSubject() throws Exception {
        answered(competency("Strong"), 1, 1, 1, 1, 1);
        answered(competency("Weak"), 1, 1, 0, 0, 0);
        answered(competency("Too few"), 0, 0);
        today().andExpect(jsonPath("$.items[0].title").value("Weak"));

        // A subject whose competencies are not known yet competes as a whole
        todayIs(MONDAY.plusDays(1));
        Category other = newCategory(tenant, null);
        other.setName("Other");
        categoryRepository.save(other);
        answered(other, 1, 0, 0, 0);
        today().andExpect(jsonPath("$.items[0].title").value("Other"))
                .andExpect(jsonPath("$.items[0].targetUuid").value(other.getUuid()));
    }

    @Test
    void theStartingTestDecidesOnTheFirstDay() throws Exception {
        Category weak = newCategory(tenant, null);
        weak.setName("Weak");
        categoryRepository.save(weak);
        Question right = newMcq(category, 1);
        Question wrong = newMcq(weak, 1);
        lesson(5);
        home().andExpect(jsonPath("$.programme.totalItems").value(1)); // created before the test

        submit(uuidOf(start("\"sessionType\":\"DIAGNOSTIC\"")), choice(right, 0), choice(wrong, 1));
        today().andExpect(jsonPath("$.items[*].type", contains("COMPETENCY", "LESSON")))
                .andExpect(jsonPath("$.items[0].title").value("Weak"));
    }

    // ---- Doing it ----

    @Test
    void stepsAreTickedWhenDone() throws Exception {
        goal(60);
        Question due = newMcq(category, 1);
        due(due);
        answered(competency("Skill"), 1, 0, 0, 0, 0);
        Lesson lesson = lesson(6);
        Question daily = newMcq(category, 1);
        newDailyQuiz(MONDAY, daily);
        String before = body(today().andExpect(jsonPath("$.items", hasSize(4))));

        String review = startItem(before, 0).andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionType").value("TRAINING"))
                .andExpect(jsonPath("$.questions[*].uuid", contains(due.getUuid())))
                .andReturn().getResponse().getContentAsString();
        String session = JsonPath.read(review, "$.uuid");
        startItem(before, 0).andExpect(jsonPath("$.uuid").value(session)); // the same one
        today().andExpect(jsonPath("$.items[0].done").value(false));
        submit(session, choice(due, 0));
        today().andExpect(jsonPath("$.items[*].done", contains(true, false, false, false)));

        submit(JsonPath.read(body(startItem(before, 1).andExpect(jsonPath("$.questions", hasSize(5)))), "$.uuid"));
        startItem(before, 2).andExpect(status().isBadRequest());
        startItem(before, 3).andExpect(status().isBadRequest());
        send(student, HttpMethod.POST, "/lesson-path/lessons/" + lesson.getUuid() + "/complete", null,
                PermissionCodes.TENANT_LESSON_PROGRESS_UPDATE).andExpect(status().isOk());
        submit(uuidOf(start("\"sessionType\":\"DAILY\"")), choice(daily, 0));

        String after = body(today().andExpect(jsonPath("$.items[*].done", contains(true, true, true, true)))
                .andExpect(jsonPath("$.remainingMinutes").value(0)));
        assertThat((List<String>) JsonPath.read(after, "$.items[*].uuid"))
                .isEqualTo(JsonPath.read(before, "$.items[*].uuid"));
        home().andExpect(jsonPath("$.programme.doneItems").value(4));

        goal(15); // too late to change today
        today().andExpect(jsonPath("$.items", hasSize(4)));
        todayIs(MONDAY.plusDays(1));
        startItem(before, 0).andExpect(status().isNotFound());
        assertThat((List<String>) JsonPath.read(body(today()), "$.items[*].uuid"))
                .doesNotContainAnyElementsOf(JsonPath.read(before, "$.items[*].uuid"));
    }

    @Test
    void reviewingInAnotherTrainingCountsToo() throws Exception {
        Question due = newMcq(category, 1);
        due(due);
        String programme = body(today().andExpect(jsonPath("$.items[0].type").value("REVIEW")));
        submit(uuidOf(start(TRAINING + ",\"mode\":\"REVIEW\"")), choice(due, 1));
        today().andExpect(jsonPath("$.items[0].done").value(true));
        startItem(programme, 0).andExpect(status().isNotFound());
    }

    @Test
    void deletedContentLeavesTheProgramme() throws Exception {
        Lesson lesson = lesson(6);
        newDailyQuiz(MONDAY, newMcq(category, 1));
        today().andExpect(jsonPath("$.items", hasSize(2)));
        lesson = lessonRepository.findById(lesson.getId()).orElseThrow();
        lesson.setDeleted(true);
        lessonRepository.save(lesson);
        today().andExpect(jsonPath("$.items[*].type", contains("DAILY_QUIZ")));
    }

    @Test
    void aDailyQuizAlreadySentIsNotAskedAgain() throws Exception {
        Question daily = newMcq(category, 1);
        newDailyQuiz(MONDAY, daily);
        lesson(5);
        submit(uuidOf(start("\"sessionType\":\"DAILY\"")), choice(daily, 0));
        today().andExpect(jsonPath("$.items[*].type", contains("COMPETENCY", "LESSON")));
    }

    // ---- The REVIEW mode ----

    @Test
    void reviewModeDrawsWhatIsDue() throws Exception {
        Category other = newCategory(tenant, null);
        Question first = newMcq(category, 1);
        Question second = newMcq(other, 1);
        Question exam = newMcq(category, 1);
        due(first);
        due(second);
        due(exam);
        newWeeklyQuiz(MONDAY, exam);
        UserQuestionStatistics later = statistics(newMcq(category, 1), 1, 1);
        later.setNextReviewAt(MONDAY.plusDays(1).atStartOfDay());
        statisticsRepository.save(later);
        newMcq(category, 1); // never answered

        start(TRAINING + ",\"mode\":\"REVIEW\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.questions[*].uuid", containsInAnyOrder(first.getUuid(), second.getUuid())));
        start(TRAINING + ",\"mode\":\"REVIEW\",\"categoryUuid\":\"" + other.getUuid() + "\"")
                .andExpect(jsonPath("$.questions[*].uuid", contains(second.getUuid())));
        start(newStudent(tenant), TRAINING + ",\"mode\":\"REVIEW\"").andExpect(status().isNotFound());
    }

    // ---- Access ----

    @Test
    void belongsToOneStudent() throws Exception {
        due(newMcq(category, 1));
        String programme = body(today());
        String uuid = JsonPath.read(programme, "$.items[0].uuid");
        start(newStudent(tenant), TRAINING + ",\"programmeItemUuid\":\"" + uuid + "\"").andExpect(status().isNotFound());
        Staff staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        send(staff, HttpMethod.GET, "/student/programme/today", null, PermissionCodes.TENANT_SESSION_READ)
                .andExpect(status().isBadRequest());

        startItem(programme, 0).andExpect(status().isCreated());
        transactionTemplate.executeWithoutResult(status -> studentDataEraser.erase(student.getId()));
        assertThat(programmeRepository.findByStudent_IdAndDate(student.getId(), MONDAY)).isEmpty();
    }

    private Category competency(String name) {
        return categoryRepository.save(Category.builder().tenant(tenant).parent(category).name(name)
                .slug("skill-" + UUID.randomUUID()).competency(true).build());
    }

    /** One question per number, not due yet: how many right answers in a row, 0 when the last one was wrong. */
    private void answered(Category owner, int... repetitions) {
        for (int rightInARow : repetitions) {
            statisticsRepository.save(statistics(newMcq(owner, 1), 1, rightInARow));
        }
    }

    private void due(Question question) {
        UserQuestionStatistics statistics = statistics(question, 1, 1);
        statistics.setNextReviewAt(MONDAY.minusDays(1).atStartOfDay());
        statisticsRepository.save(statistics);
    }

    private Lesson lesson(int minutes) {
        Lesson lesson = newLesson(1, newMcq(category, 1));
        lesson.setCompletionTime(minutes);
        return lessonRepository.save(lesson);
    }

    private Question[] questions(int count) {
        Question[] questions = new Question[count];
        for (int i = 0; i < count; i++) {
            questions[i] = newMcq(category, 1);
        }
        return questions;
    }

    private void goal(int minutes) throws Exception {
        send(student, HttpMethod.PUT, "/student/goal", "{\"examDate\":\"" + MONDAY.plusDays(18)
                + "\",\"targetScore\":400,\"dailyMinutes\":" + minutes + "}").andExpect(status().isOk());
    }

    private ResultActions today() throws Exception {
        return send(student, HttpMethod.GET, "/student/programme/today", null, PermissionCodes.TENANT_SESSION_READ);
    }

    private ResultActions home() throws Exception {
        return send(student, HttpMethod.GET, "/student/home", null, PermissionCodes.TENANT_SESSION_READ);
    }

    private ResultActions startItem(String programme, int index) throws Exception {
        String uuid = JsonPath.read(programme, "$.items[" + index + "].uuid");
        return start(TRAINING + ",\"programmeItemUuid\":\"" + uuid + "\"");
    }

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString();
    }

    private ResultActions send(User user, HttpMethod method, String path, String json, String... permissions)
            throws Exception {
        var request = request(method, ApiPaths.BASE + path);
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mockMvc.perform(request.with(authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permissions)))));
    }
}
