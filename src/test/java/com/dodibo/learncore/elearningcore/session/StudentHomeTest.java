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

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StudentHomeTest extends QuizTestSupport {

    private static final String TRAINING = "\"sessionType\":\"TRAINING\"";
    private static final String DAILY = "\"sessionType\":\"DAILY\"";
    private static final String WEEKLY = "\"sessionType\":\"WEEKLY\"";

    @Test
    void newStudentGetsAnEmptyHome() throws Exception {
        home().andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(student.getUsername()))
                .andExpect(jsonPath("$.xp").value(0))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.streak.days").value(0))
                .andExpect(jsonPath("$.streak.activeDates", empty()))
                .andExpect(jsonPath("$.dailyQuiz.available").value(false))
                .andExpect(jsonPath("$.weeklyQuiz.available").value(false))
                .andExpect(jsonPath("$.todayLesson").isEmpty())
                .andExpect(jsonPath("$.lastActivity").isEmpty());
    }

    @Test
    void onlyStudentsHaveAHome() throws Exception {
        Staff staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        home(staff).andExpect(status().isBadRequest());
        mockMvc.perform(get(ApiPaths.BASE + "/student/home")).andExpect(status().is4xxClientError());
    }

    // ---- Daily quiz, exam, last activity ----

    @Test
    void dailyQuizFollowsTheStudentsProgress() throws Exception {
        Question question = newMcq(category, 1);
        // The written question and the one without a right option are never asked in a daily quiz
        newDailyQuiz(MONDAY, question, newWritten(category), newMcq(category, 0));

        home().andExpect(jsonPath("$.dailyQuiz.available").value(true))
                .andExpect(jsonPath("$.dailyQuiz.questionCount").value(1))
                .andExpect(jsonPath("$.dailyQuiz.completed").value(false))
                .andExpect(jsonPath("$.dailyQuiz.sessionUuid").isEmpty());

        String uuid = uuidOf(start(DAILY));
        home().andExpect(jsonPath("$.dailyQuiz.completed").value(false))
                .andExpect(jsonPath("$.dailyQuiz.questionCount").value(1))
                .andExpect(jsonPath("$.dailyQuiz.sessionUuid").value(uuid))
                .andExpect(jsonPath("$.lastActivity").isEmpty());

        submit(uuid, choice(question, 0));
        home().andExpect(jsonPath("$.dailyQuiz.completed").value(true))
                .andExpect(jsonPath("$.xp").value(12))
                .andExpect(jsonPath("$.lastActivity.sessionUuid").value(uuid))
                .andExpect(jsonPath("$.lastActivity.sessionType").value("DAILY"))
                .andExpect(jsonPath("$.lastActivity.label").isEmpty())
                .andExpect(jsonPath("$.lastActivity.questionCount").value(1))
                .andExpect(jsonPath("$.lastActivity.scorePercentage").value(100));
        home(newStudent(tenant)).andExpect(jsonPath("$.dailyQuiz.completed").value(false));

        todayIs(MONDAY.plusDays(1));
        home().andExpect(jsonPath("$.dailyQuiz.available").value(false));
    }

    @Test
    void quizWithoutUsableQuestionIsNotOffered() throws Exception {
        newDailyQuiz(MONDAY, newMcq(category, 0));
        newWeeklyQuiz(MONDAY, newMcq(category, 0));
        home().andExpect(jsonPath("$.dailyQuiz.available").value(false))
                .andExpect(jsonPath("$.weeklyQuiz.available").value(false));
    }

    @Test
    void examIsShownUntilItCloses() throws Exception {
        Question question = newWritten(category);
        newWeeklyQuiz(MONDAY, question);
        todayIs(MONDAY.plusDays(6));
        home().andExpect(jsonPath("$.weeklyQuiz.available").value(true))
                .andExpect(jsonPath("$.weeklyQuiz.closesAt").value(MONDAY.plusDays(7) + "T00:00:00"))
                .andExpect(jsonPath("$.weeklyQuiz.status").value("NOT_STARTED"));

        String uuid = uuidOf(start(WEEKLY));
        home().andExpect(jsonPath("$.weeklyQuiz.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.weeklyQuiz.sessionUuid").value(uuid));
        submit(uuid, text(question, "secret-42"));
        home().andExpect(jsonPath("$.weeklyQuiz.status").value("GRADED"));

        todayIs(MONDAY.plusDays(7));
        home().andExpect(jsonPath("$.weeklyQuiz.available").value(false))
                .andExpect(jsonPath("$.weeklyQuiz.status").isEmpty());
    }

    // ---- Streak ----

    @Test
    void streakCountsConsecutiveDaysOfQuizzesAndLessons() throws Exception {
        Question question = newMcq(category, 1);
        Lesson lesson = newLesson(1, question);
        LocalDate friday = MONDAY.minusDays(3);
        train(friday.minusDays(2), question); // before a gap
        train(friday, question);
        train(friday.plusDays(1), question);
        todayIs(friday.plusDays(2));
        complete(lesson);
        train(MONDAY, question);
        train(MONDAY, question); // twice the same day counts once

        home().andExpect(jsonPath("$.streak.days").value(4))
                // Only the current week, although the streak began before it
                .andExpect(jsonPath("$.streak.activeDates", contains(MONDAY.toString())));

        todayIs(MONDAY.plusDays(1)); // nothing done yet today: not lost
        home().andExpect(jsonPath("$.streak.days").value(4));
        todayIs(MONDAY.plusDays(2)); // a whole day missed
        home().andExpect(jsonPath("$.streak.days").value(0));
    }

    @Test
    void emptyOrUnfinishedQuizDoesNotCountForTheStreak() throws Exception {
        newMcq(category, 1);
        submit(uuidOf(start(TRAINING))).andExpect(status().isOk());
        start(TRAINING);
        home().andExpect(jsonPath("$.streak.days").value(0));
    }

    // ---- Lesson of the day ----

    @Test
    void suggestsTheNextLessonOfTheLastSubject() throws Exception {
        Question question = newMcq(category, 1);
        Lesson first = newLesson(1, question);
        Lesson second = newLesson(2, question);
        Category mine = category;
        category = newCategory(tenant, null);
        Lesson otherSubject = newLesson(1, question);
        category = mine;

        complete(first);
        home().andExpect(jsonPath("$.todayLesson.uuid").value(second.getUuid()))
                .andExpect(jsonPath("$.todayLesson.categoryName").value(mine.getName()))
                .andExpect(jsonPath("$.todayLesson.position").value(2))
                .andExpect(jsonPath("$.todayLesson.totalLessons").value(2));

        // Training on the other subject makes it the last one
        Question other = newMcq(otherSubject.getCategory(), 1);
        todayIs(MONDAY.plusDays(1));
        String uuid = uuidOf(start(TRAINING + ",\"categoryUuid\":\"" + otherSubject.getCategory().getUuid() + "\""));
        submit(uuid, choice(other, 0));
        home().andExpect(jsonPath("$.todayLesson.uuid").value(otherSubject.getUuid()))
                .andExpect(jsonPath("$.lastActivity.label").value(otherSubject.getCategory().getName()));

        // Finished subject: back to the one before
        complete(otherSubject);
        home().andExpect(jsonPath("$.todayLesson.uuid").value(second.getUuid()));
        complete(second);
        home().andExpect(jsonPath("$.todayLesson").isEmpty());
    }

    @Test
    void premiumLessonIsNotSuggestedToAFreeStudent() throws Exception {
        Question question = newMcq(category, 1);
        Lesson premium = newLesson(1, question);
        premium.setIsPremium(true);
        lessonRepository.save(premium);
        newLesson(2, question);
        home().andExpect(jsonPath("$.todayLesson").isEmpty());
    }

    @Test
    void numberOfQueriesDoesNotDependOnTheAmountOfData() throws Exception {
        Question question = newMcq(category, 1);
        complete(newLesson(1, question));
        train(MONDAY, question);
        long small = queries();
        for (int i = 2; i <= 6; i++) {
            complete(newLesson(i, question));
            train(MONDAY.plusDays(i), question);
        }
        assertThat(queries()).isEqualTo(small);
    }

    private long queries() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        home().andExpect(status().isOk());
        long queries = statistics.getPrepareStatementCount();
        statistics.setStatisticsEnabled(false);
        assertThat(queries).isPositive();
        return queries;
    }

    private void train(LocalDate day, Question question) throws Exception {
        todayIs(day);
        submit(uuidOf(start(TRAINING)), choice(question, 0)).andExpect(status().isOk());
    }

    private void complete(Lesson lesson) throws Exception {
        mockMvc.perform(post(ApiPaths.BASE + "/lesson-path/lessons/" + lesson.getUuid() + "/complete")
                .with(as(student, PermissionCodes.TENANT_LESSON_PROGRESS_UPDATE))).andExpect(status().isOk());
    }

    private ResultActions home() throws Exception {
        return home(student);
    }

    private ResultActions home(User user) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/student/home")
                .with(as(user, PermissionCodes.TENANT_SESSION_READ)));
    }

    private static RequestPostProcessor as(User user, String permission) {
        return authentication(new UsernamePasswordAuthenticationToken(
                user, null, AuthorityUtils.createAuthorityList(permission)));
    }
}
