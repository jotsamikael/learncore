package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.bookmark.Bookmark;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QuizResultTest extends QuizTestSupport {

    private static final String TRAINING = "\"sessionType\":\"TRAINING\"";
    private static final String DAILY = "\"sessionType\":\"DAILY\"";
    private static final String WEEKLY = "\"sessionType\":\"WEEKLY\"";

    // ---- Result ----

    @Test
    void trainingResultIsSplitByCategoryAndHasNoRank() throws Exception {
        Category other = newCategory(tenant, null);
        Question right = newMcq(category, 1);
        Question wrong = newMcq(category, 1);
        newMcq(other, 1); // skipped
        String uuid = uuidOf(start(TRAINING));
        submit(uuid, choice(right, 0), choice(wrong, 1));

        String mine = "$.byCategory[?(@.categoryUuid=='%s')]".formatted(category.getUuid());
        String others = "$.byCategory[?(@.categoryUuid=='%s')]".formatted(other.getUuid());
        read(student, uuid, "result").andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(uuid))
                .andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.totalQuestions").value(3))
                .andExpect(jsonPath("$.correctAnswers").value(1))
                .andExpect(jsonPath("$.scorePercentage").value(33.33))
                .andExpect(jsonPath("$.xpEarned").value(2))
                .andExpect(jsonPath("$.rank").isEmpty())
                .andExpect(jsonPath("$.participants").isEmpty())
                .andExpect(jsonPath("$.reviewAvailableAt").isEmpty())
                .andExpect(jsonPath("$.byCategory", hasSize(2)))
                .andExpect(jsonPath(mine + ".totalQuestions").value(2))
                .andExpect(jsonPath(mine + ".correctAnswers").value(1))
                .andExpect(jsonPath(others + ".totalQuestions").value(1))
                .andExpect(jsonPath(others + ".correctAnswers").value(0));
    }

    @Test
    void equalScoresShareTheirRank() throws Exception {
        Question question = newMcq(category, 1);
        newDailyQuiz(MONDAY, question);
        Student second = newStudent(tenant);
        Student last = newStudent(tenant);
        start(newStudent(tenant), DAILY); // started but never submitted: not a participant
        String first = submitDaily(student, choice(question, 0));
        String tied = submitDaily(second, choice(question, 0));
        String wrong = submitDaily(last, choice(question, 1));
        // Another day's quiz must not count
        todayIs(MONDAY.plusDays(1));
        newDailyQuiz(MONDAY.plusDays(1), question);
        submitDaily(last, choice(question, 0));

        read(student, first, "result").andExpect(jsonPath("$.rank").value(1))
                .andExpect(jsonPath("$.participants").value(3));
        read(second, tied, "result").andExpect(jsonPath("$.rank").value(1));
        read(last, wrong, "result").andExpect(jsonPath("$.rank").value(3));
    }

    // ---- Review ----

    @Test
    void reviewShowsMyAnswersNextToTheRightOnes() throws Exception {
        Question wrong = newMcq(category, 2);
        Question skipped = newMcq(category, 1);
        newDailyQuiz(MONDAY, wrong, skipped);
        Bookmark bookmark = bookmarkRepository.save(
                Bookmark.builder().tenant(tenant).user(student).question(wrong).build());
        List<QuestionOption> options = optionsOf(wrong);
        String uuid = submitDaily(student, choice(wrong, 0, 2));

        read(student, uuid, "review").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].question.uuid", contains(wrong.getUuid(), skipped.getUuid())))
                .andExpect(jsonPath("$.items[0].question.position").value(1))
                .andExpect(jsonPath("$.items[0].question.options", hasSize(3)))
                .andExpect(jsonPath("$.items[0].question.bookmarkUuid").value(bookmark.getUuid()))
                .andExpect(jsonPath("$.items[0].question.correction.explanation").value("Because"))
                .andExpect(jsonPath("$.items[0].question.correction.correctOptionUuids",
                        containsInAnyOrder(options.get(0).getUuid(), options.get(1).getUuid())))
                .andExpect(jsonPath("$.items[0].myAnswer.answered").value(true))
                .andExpect(jsonPath("$.items[0].myAnswer.selectedOptionUuids",
                        containsInAnyOrder(options.get(0).getUuid(), options.get(2).getUuid())))
                .andExpect(jsonPath("$.items[0].myAnswer.correct").value(false))
                .andExpect(jsonPath("$.items[0].myAnswer.maxScore").value(1))
                .andExpect(jsonPath("$.items[0].referenceAnswer").isEmpty())
                .andExpect(jsonPath("$.items[1].myAnswer.answered").value(false))
                .andExpect(jsonPath("$.items[1].myAnswer.selectedOptionUuids", hasSize(0)));
    }

    @Test
    void aDeletedOptionIsShownOnlyIfItWasChosen() throws Exception {
        Question question = newMcq(category, 1);
        newDailyQuiz(MONDAY, question);
        Student other = newStudent(tenant);
        String chose = submitDaily(student, choice(question, 2));
        String didNot = submitDaily(other, choice(question, 0));
        QuestionOption deleted = optionsOf(question).get(2);
        deleted.setDeleted(true);
        optionRepository.save(deleted);

        read(student, chose, "review").andExpect(jsonPath("$.items[0].question.options", hasSize(3)))
                .andExpect(jsonPath("$.items[0].myAnswer.selectedOptionUuids", contains(deleted.getUuid())));
        read(other, didNot, "review").andExpect(jsonPath("$.items[0].question.options", hasSize(2)));
    }

    @Test
    void examReviewOpensOnceNobodyCanSubmitAnymore() throws Exception {
        Question written = written("42", 1, GradingStrategy.EXACT_MATCH);
        newWeeklyQuiz(MONDAY, written);
        String uuid = uuidOf(start(WEEKLY));
        submit(uuid, text(written, "41"));

        String opensAt = MONDAY.plusDays(8) + "T00:00:00";
        read(student, uuid, "result").andExpect(status().isOk())
                .andExpect(jsonPath("$.rank").value(1))
                .andExpect(jsonPath("$.reviewAvailableAt").value(opensAt));
        todayIs(MONDAY.plusDays(7)); // closed, but late answers are still accepted
        String refused = read(student, uuid, "review").andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertThat(refused).doesNotContain("42").doesNotContain("Because");

        todayIs(MONDAY.plusDays(8));
        read(student, uuid, "review").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].myAnswer.answerText").value("41"))
                .andExpect(jsonPath("$.items[0].myAnswer.correct").value(false))
                .andExpect(jsonPath("$.items[0].referenceAnswer").value("42"));
    }

    // ---- General ----

    @Test
    void anAnswerWaitingForItsCorrectionHasNoScoreYet() throws Exception {
        Question essay = written("reference", 5, GradingStrategy.RUBRIC);
        newWeeklyQuiz(MONDAY, essay);
        String uuid = uuidOf(start(WEEKLY));
        submit(uuid, text(essay, "my essay")).andExpect(status().isAccepted());

        read(student, uuid, "result").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADING"))
                .andExpect(jsonPath("$.correctAnswers").isEmpty())
                .andExpect(jsonPath("$.rank").isEmpty())
                .andExpect(jsonPath("$.participants").value(0))
                .andExpect(jsonPath("$.byCategory", hasSize(0)));
        todayIs(MONDAY.plusDays(8));
        read(student, uuid, "review").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].myAnswer.answered").value(true))
                .andExpect(jsonPath("$.items[0].myAnswer.correct").isEmpty());
    }

    @Test
    void refusedBeforeSubmissionAndForOtherStudents() throws Exception {
        Question question = newMcq(category, 1);
        String uuid = uuidOf(start(TRAINING));
        for (String page : List.of("result", "review")) {
            read(student, uuid, page).andExpect(status().isBadRequest());
        }
        submit(uuid, choice(question, 0));
        for (String page : List.of("result", "review")) {
            read(student, uuid, page).andExpect(status().isOk());
            read(newStudent(tenant), uuid, page).andExpect(status().isNotFound());
            read(student, "qs_unknown", page).andExpect(status().isNotFound());
        }
    }

    @Test
    void numberOfQueriesDoesNotDependOnTheNumberOfQuestions() throws Exception {
        long small = queriesToReview(2);
        todayIs(MONDAY.plusWeeks(2));
        assertThat(queriesToReview(10)).isEqualTo(small);
    }

    private long queriesToReview(int count) throws Exception {
        Question[] questions = new Question[count];
        String[] answers = new String[count];
        for (int i = 0; i < count; i++) {
            Category own = newCategory(tenant, null);
            questions[i] = i % 2 == 0 ? newMcq(own, 1) : written("42", 1, GradingStrategy.EXACT_MATCH);
            answers[i] = i % 2 == 0 ? choice(questions[i], 0) : text(questions[i], "42");
        }
        LocalDate start = LocalDate.now(clock);
        newWeeklyQuiz(start, questions);
        String uuid = uuidOf(start(WEEKLY));
        submit(uuid, answers);
        todayIs(start.plusDays(8));

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        read(student, uuid, "result").andExpect(status().isOk());
        read(student, uuid, "review").andExpect(jsonPath("$.items", hasSize(count)));
        long queries = statistics.getPrepareStatementCount();
        statistics.setStatisticsEnabled(false);
        assertThat(queries).isPositive();
        return queries;
    }

    private String submitDaily(Student owner, String... answers) throws Exception {
        String uuid = uuidOf(start(owner, DAILY));
        submit(owner, uuid, body(answers)).andExpect(status().isOk());
        return uuid;
    }

    private ResultActions read(User user, String uuid, String page) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/quiz-sessions/" + uuid + "/" + page)
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_READ)))));
    }
}
