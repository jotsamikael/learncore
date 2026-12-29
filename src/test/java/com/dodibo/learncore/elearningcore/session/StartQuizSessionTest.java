package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.elearningcore.bookmark.Bookmark;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StartQuizSessionTest extends QuizTestSupport {

    // ---- Training ----

    @Test
    void trainingReturnsTheQuestionsWithTheirCorrection() throws Exception {
        Question question = newMcq(category, 2);

        start("\"sessionType\":\"TRAINING\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.timeLimitSeconds").isEmpty())
                .andExpect(jsonPath("$.questions", hasSize(1)))
                .andExpect(jsonPath("$.questions[0].uuid").value(question.getUuid()))
                .andExpect(jsonPath("$.questions[0].position").value(1))
                .andExpect(jsonPath("$.questions[0].categoryName").value(category.getName()))
                .andExpect(jsonPath("$.questions[0].multipleAnswers").value(true))
                .andExpect(jsonPath("$.questions[0].options", hasSize(3)))
                .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist())
                .andExpect(jsonPath("$.questions[0].correction.correctOptionUuids", hasSize(2)))
                .andExpect(jsonPath("$.questions[0].correction.explanation").value("Because"));
    }

    @Test
    void trainingRespectsTheCountCategoryAndDifficulty() throws Exception {
        Category child = newCategory(tenant, category);
        Category grandChild = newCategory(tenant, child);
        newMcq(category, 1);
        newMcq(child, 1);
        Question deep = newMcq(grandChild, 1);
        deep.setDifficultyLevel(DifficultyLevel.HARD);
        questionRepository.save(deep);
        newMcq(newCategory(tenant, null), 1);

        start("\"sessionType\":\"TRAINING\"").andExpect(jsonPath("$.questions", hasSize(4)));
        start("\"sessionType\":\"TRAINING\",\"questionCount\":2").andExpect(jsonPath("$.questions", hasSize(2)));
        start("\"sessionType\":\"TRAINING\",\"categoryUuid\":\"%s\"".formatted(category.getUuid()))
                .andExpect(jsonPath("$.questions", hasSize(3)));
        start("\"sessionType\":\"TRAINING\",\"difficulty\":\"HARD\"")
                .andExpect(jsonPath("$.questions[*].uuid", contains(deep.getUuid())));
    }

    @Test
    void trainingOnlyDrawsQuestionsThePhoneCanCorrect() throws Exception {
        Question good = newMcq(category, 1);
        newWritten(category);
        newMcq(category, 0); // no right option
        Question deleted = newMcq(category, 1);
        deleted.setDeleted(true);
        questionRepository.save(deleted);
        newMcq(newCategory(newTenant(), null), 1); // another school

        start("\"sessionType\":\"TRAINING\"")
                .andExpect(jsonPath("$.questions[*].uuid", contains(good.getUuid())));
    }

    @Test
    void trainingNeverRevealsAnExamThatIsNotOver() throws Exception {
        Question current = newMcq(category, 1);
        Question next = newMcq(category, 1);
        Question past = newMcq(category, 1);
        newWeeklyQuiz(MONDAY, current);
        newWeeklyQuiz(MONDAY.plusWeeks(1), next);
        newWeeklyQuiz(MONDAY.minusDays(8), past);
        newWeeklyQuiz(MONDAY.minusDays(7), newMcq(category, 1)); // closed, but late answers are still accepted

        start("\"sessionType\":\"TRAINING\"").andExpect(jsonPath("$.questions[*].uuid", contains(past.getUuid())));
    }

    @Test
    void trainingOnMistakesOrBookmarks() throws Exception {
        Question missed = newMcq(category, 1);
        Question known = newMcq(category, 1);
        Question saved = newMcq(category, 1);
        statisticsRepository.save(statistics(missed, 2, 0));
        statisticsRepository.save(statistics(known, 2, 1));
        Bookmark bookmark = bookmarkRepository.save(
                Bookmark.builder().tenant(tenant).user(student).question(saved).build());
        // Another student's bookmark must not count
        bookmarkRepository.save(Bookmark.builder().tenant(tenant).user(newStudent(tenant)).question(known).build());

        start("\"sessionType\":\"TRAINING\",\"mode\":\"MISTAKES\"")
                .andExpect(jsonPath("$.questions[*].uuid", contains(missed.getUuid())))
                .andExpect(jsonPath("$.questions[0].bookmarkUuid").isEmpty());
        start("\"sessionType\":\"TRAINING\",\"mode\":\"BOOKMARKS\"")
                .andExpect(jsonPath("$.questions[*].uuid", contains(saved.getUuid())))
                .andExpect(jsonPath("$.questions[0].bookmarkUuid").value(bookmark.getUuid()));
    }

    // ---- Daily ----

    @Test
    void dailyKeepsItsOrderAndReopensTheSameSession() throws Exception {
        Question first = newMcq(category, 1);
        Question second = newMcq(category, 1);
        newDailyQuiz(MONDAY, second, first);

        String uuid = uuidOf(start("\"sessionType\":\"DAILY\"")
                .andExpect(jsonPath("$.questions[*].uuid", contains(second.getUuid(), first.getUuid()))));

        start("\"sessionType\":\"DAILY\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.uuid").value(uuid))
                .andExpect(jsonPath("$.questions[*].uuid", contains(second.getUuid(), first.getUuid())));

        todayIs(MONDAY.plusDays(1));
        start("\"sessionType\":\"DAILY\"").andExpect(status().isNotFound());
    }

    @Test
    void doubleTapCreatesOnlyOneSession() throws Exception {
        newDailyQuiz(MONDAY, newMcq(category, 1));
        int taps = 6;
        try (ExecutorService pool = Executors.newFixedThreadPool(taps)) {
            Callable<String> tap = () -> uuidOf(start("\"sessionType\":\"DAILY\"").andExpect(status().isCreated()));
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < taps; i++) {
                results.add(pool.submit(tap));
            }
            String uuid = results.get(0).get();
            for (Future<String> result : results) {
                assertThat(result.get()).isEqualTo(uuid);
            }
        }
        assertThat(sessionRepository.findAll()).filteredOn(s -> s.getUser().getId().equals(student.getId())).hasSize(1);
    }

    // ---- Weekly ----

    @Test
    void weeklyExamHidesTheAnswersAndClosesAfterSevenDays() throws Exception {
        Question choice = newMcq(category, 1);
        Question written = newWritten(category);
        newWeeklyQuiz(MONDAY, choice, written);

        todayIs(MONDAY.plusDays(6));
        String body = start("\"sessionType\":\"WEEKLY\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeLimitSeconds").value(2400))
                .andExpect(jsonPath("$.questions[*].uuid", contains(choice.getUuid(), written.getUuid())))
                .andExpect(jsonPath("$.questions[0].correction").isEmpty())
                .andExpect(jsonPath("$.questions[1].correction").isEmpty())
                .andExpect(jsonPath("$.questions[1].answerFormat").value("NUMBER"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("Because").doesNotContain("secret-42").doesNotContain("\"correct\"");

        todayIs(MONDAY.plusDays(7));
        start("\"sessionType\":\"WEEKLY\"").andExpect(status().isNotFound());
    }

    // ---- Lesson ----

    @Test
    void lessonReturnsItsExercisesUnlessItIsLocked() throws Exception {
        Question exercise = newMcq(category, 1);
        Lesson first = newLesson(1, exercise);
        Lesson second = newLesson(2, newMcq(category, 1));

        start("\"sessionType\":\"LESSON\",\"lessonUuid\":\"%s\"".formatted(first.getUuid()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.questions[*].uuid", contains(exercise.getUuid())));
        start("\"sessionType\":\"LESSON\",\"lessonUuid\":\"%s\"".formatted(second.getUuid()))
                .andExpect(status().isBadRequest());
        start("\"sessionType\":\"LESSON\"").andExpect(status().isBadRequest());
    }

    // ---- General ----

    @Test
    void refusedRequests() throws Exception {
        start("\"sessionType\":\"TRAINING\"").andExpect(status().isNotFound()); // no question yet
        start("\"mode\":\"RANDOM\"").andExpect(status().isBadRequest());
        start("\"sessionType\":\"TRAINING\",\"questionCount\":51").andExpect(status().isBadRequest());
        start("\"sessionType\":\"TRAINING\",\"categoryUuid\":\"%s\""
                .formatted(newCategory(newTenant(), null).getUuid())).andExpect(status().isNotFound());

        User staff = userRepository.save(Staff.builder().tenant(tenant).email(UUID.randomUUID() + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
        start(staff, "\"sessionType\":\"TRAINING\"").andExpect(status().isBadRequest());
    }

    /** Twelve questions must not cost more queries than two: that would be the N+1 problem. */
    @Test
    void numberOfQueriesDoesNotDependOnTheNumberOfQuestions() throws Exception {
        newDailyQuiz(MONDAY, newMcq(category, 1), newMcq(category, 1));
        long small = queriesToReopenDaily();

        todayIs(MONDAY.plusDays(1));
        Question[] many = new Question[12];
        for (int i = 0; i < many.length; i++) {
            many[i] = newMcq(newCategory(tenant, null), 1);
        }
        newDailyQuiz(MONDAY.plusDays(1), many);

        assertThat(queriesToReopenDaily()).isEqualTo(small);
    }

    private long queriesToReopenDaily() throws Exception {
        start("\"sessionType\":\"DAILY\"").andExpect(status().isCreated());
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        start("\"sessionType\":\"DAILY\"").andExpect(status().isCreated());
        long count = statistics.getPrepareStatementCount();
        statistics.setStatisticsEnabled(false);
        assertThat(count).isPositive();
        return count;
    }
}
