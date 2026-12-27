package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatistics;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.xp.XpEvent;
import com.dodibo.learncore.elearningcore.xp.XpEventRepository;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import com.dodibo.learncore.user.User;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SubmitQuizTest extends QuizTestSupport {

    private static final String TRAINING = "\"sessionType\":\"TRAINING\"";
    private static final String DAILY = "\"sessionType\":\"DAILY\"";
    private static final String WEEKLY = "\"sessionType\":\"WEEKLY\"";

    @Autowired StudentRepository studentRepository;
    @Autowired XpEventRepository xpEventRepository;

    // ---- Grading ----

    @Test
    void choiceNeedsEveryRightOptionAndNoWrongOne() throws Exception {
        Question exact = newMcq(category, 2);
        Question incomplete = newMcq(category, 2);
        Question tooMany = newMcq(category, 2);
        Question skipped = newMcq(category, 2);
        String uuid = uuidOf(start(TRAINING));

        submit(uuid, choice(exact, 1, 0), choice(incomplete, 0), choice(tooMany, 0, 1, 2), choice(skipped))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uuid").value(uuid))
                .andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.totalQuestions").value(4))
                .andExpect(jsonPath("$.correctAnswers").value(1))
                .andExpect(jsonPath("$.scorePercentage").value(25.0))
                .andExpect(jsonPath("$.xpEarned").value(2));
    }

    @Test
    void examGradesWrittenAnswersByPoints() throws Exception {
        Question mcq = newMcq(category, 1);
        Question written = written("2.5", 3, GradingStrategy.EXACT_MATCH);
        newWeeklyQuiz(MONDAY, mcq, written);
        String uuid = uuidOf(start(WEEKLY));

        // 3 points out of 4, and 2 XP + 50 for the exam
        submit(uuid, choice(mcq, 1), text(written, "2,50")).andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswers").value(1))
                .andExpect(jsonPath("$.scorePercentage").value(75.0))
                .andExpect(jsonPath("$.xpEarned").value(52));
    }

    @Test
    void answerWithoutGraderWaitsAndEarnsNothingYet() throws Exception {
        Question mcq = newMcq(category, 1);
        Question essay = written("reference", 5, GradingStrategy.RUBRIC);
        newWeeklyQuiz(MONDAY, mcq, essay);
        String uuid = uuidOf(start(WEEKLY));

        for (int i = 0; i < 2; i++) {
            submit(uuid, choice(mcq, 0), text(essay, "my essay")).andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.status").value("GRADING"))
                    .andExpect(jsonPath("$.correctAnswers").isEmpty())
                    .andExpect(jsonPath("$.scorePercentage").isEmpty())
                    .andExpect(jsonPath("$.xpEarned").value(0));
        }
        assertThat(reload(student).getXp()).isZero();

        // Left blank, the same question needs no correction
        Student other = newStudent(tenant);
        submit(other, uuidOf(start(other, WEEKLY)), body(choice(mcq, 0))).andExpect(status().isOk())
                .andExpect(jsonPath("$.scorePercentage").value(16.67));
    }

    @Test
    void optionDeletedDuringTheQuizDoesNotLoseTheAnswers() throws Exception {
        Question question = newMcq(category, 1);
        String uuid = uuidOf(start(TRAINING));
        QuestionOption deleted = optionsOf(question).get(2);
        deleted.setDeleted(true);
        optionRepository.save(deleted);

        submit(uuid, choice(question, 2)).andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswers").value(0));
    }

    // ---- XP ----

    @Test
    void sendingAgainChangesNothing() throws Exception {
        Question question = newMcq(category, 1);
        newDailyQuiz(MONDAY, question);
        String uuid = uuidOf(start(DAILY));

        submit(uuid, choice(question, 1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswers").value(0))
                .andExpect(jsonPath("$.xpEarned").value(10));
        // The correction is known now: a better answer must not count
        submit(uuid, choice(question, 0)).andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswers").value(0))
                .andExpect(jsonPath("$.xpEarned").value(10));

        assertThat(reload(student).getXp()).isEqualTo(10);
        assertThat(xpEvents()).extracting(XpEvent::getAmount).containsExactly(10);
        assertThat(statistics(question).getAttempts()).isEqualTo(1);
        start(DAILY).andExpect(jsonPath("$.uuid").value(uuid)).andExpect(jsonPath("$.status").value("GRADED"));
    }

    @Test
    void simultaneousSendingsCountOnce() throws Exception {
        Question question = newMcq(category, 1);
        newDailyQuiz(MONDAY, question);
        String daily = uuidOf(start(DAILY));
        List<String> uuids = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            uuids.add(daily);
            uuids.add(uuidOf(start(TRAINING)));
        }
        try (ExecutorService pool = Executors.newFixedThreadPool(uuids.size())) {
            List<Future<ResultActions>> results = new ArrayList<>();
            for (String uuid : uuids) {
                Callable<ResultActions> send = () -> submit(uuid, choice(question, 0));
                results.add(pool.submit(send));
            }
            for (Future<ResultActions> result : results) {
                result.get().andExpect(status().isOk());
            }
        }
        // Daily 12 once, and 2 for each of the 4 training sessions
        assertThat(reload(student).getXp()).isEqualTo(20);
        assertThat(xpEvents()).hasSize(5);
        assertThat(statistics(question).getAttempts()).isEqualTo(5);
    }

    @Test
    void levelFollowsTheXpAndAnEmptyQuizEarnsNothing() throws Exception {
        Question question = newMcq(category, 1);
        newDailyQuiz(MONDAY, question);
        student.setXp(999);
        student = userRepository.save(student);

        submit(uuidOf(start(DAILY))).andExpect(status().isOk())
                .andExpect(jsonPath("$.correctAnswers").value(0))
                .andExpect(jsonPath("$.scorePercentage").value(0))
                .andExpect(jsonPath("$.xpEarned").value(0));
        assertThat(xpEvents()).isEmpty();
        assertThat(statisticsRepository.findByUser_IdAndQuestion_IdIn(student.getId(), List.of(question.getId())))
                .isEmpty();

        submit(uuidOf(start(TRAINING)), choice(question, 0)).andExpect(jsonPath("$.xpEarned").value(2));
        assertThat(reload(student).getXp()).isEqualTo(1001);
        assertThat(reload(student).getLevel()).isEqualTo(2);
    }

    // ---- Statistics ----

    @Test
    void aWrongAnswerFeedsTheMistakesModeUntilItIsCorrected() throws Exception {
        Question question = newMcq(category, 1);
        String mistakes = TRAINING + ",\"mode\":\"MISTAKES\"";
        start(mistakes).andExpect(status().isNotFound());

        submit(uuidOf(start(TRAINING)), choice(question, 1));
        String uuid = uuidOf(start(mistakes)
                .andExpect(jsonPath("$.questions[*].uuid", contains(question.getUuid()))));

        submit(uuid, choice(question, 0));
        start(mistakes).andExpect(status().isNotFound());
        UserQuestionStatistics statistics = statistics(question);
        assertThat(statistics.getAttempts()).isEqualTo(2);
        assertThat(statistics.getCorrectAttempts()).isEqualTo(1);
        assertThat(statistics.getMasteryScore()).isEqualByComparingTo("0.5");
        assertThat(statistics.getNextReviewAt()).isEqualTo(MONDAY.plusDays(1).atTime(12, 0));
    }

    // ---- Time ----

    @Test
    void impossibleTimesFromThePhoneAreCorrected() throws Exception {
        Question question = newMcq(category, 1);
        String offline = uuidOf(start(TRAINING));
        String wrongClock = uuidOf(start(TRAINING));
        String noTime = uuidOf(start(TRAINING));
        ZoneId zone = ZoneId.systemDefault();
        LocalDateTime noon = MONDAY.atTime(12, 0);
        when(clock.instant()).thenReturn(noon.plusHours(3).atZone(zone).toInstant());

        String client = ",\"client\":{\"appVersion\":\"1.0.0\",\"platform\":\"ANDROID\",\"wentOffline\":true}";
        send(offline, "\"finishedAt\":\"%s\",\"durationSeconds\":540%s"
                .formatted(noon.plusMinutes(10).atZone(zone).toInstant(), client), question)
                .andExpect(status().isOk()).andExpect(jsonPath("$.durationSeconds").value(540));
        send(wrongClock, "\"finishedAt\":\"2050-01-01T00:00:00Z\",\"durationSeconds\":999999", question)
                .andExpect(jsonPath("$.durationSeconds").value(3 * 3600));
        send(noTime, "\"client\":{\"platform\":\"IOS\"}", question)
                .andExpect(jsonPath("$.durationSeconds").value(3 * 3600));

        QuizSession saved = session(offline);
        assertThat(saved.getCompletedAt()).isEqualTo(noon.plusMinutes(10));
        assertThat(saved.getSubmittedAt()).isEqualTo(noon.plusHours(3));
        assertThat(saved.getClientPlatform()).isEqualTo("ANDROID");
        assertThat(saved.isWentOffline()).isTrue();
        assertThat(session(wrongClock).getCompletedAt()).isEqualTo(noon.plusHours(3));
        assertThat(session(noTime).isWentOffline()).isFalse();
    }

    @Test
    void examAcceptsLateAnswersForOneDay() throws Exception {
        Question question = newMcq(category, 1);
        newWeeklyQuiz(MONDAY, question);
        Student late = newStudent(tenant);
        String inTime = uuidOf(start(WEEKLY));
        String tooLate = uuidOf(start(late, WEEKLY));

        todayIs(MONDAY.plusDays(7));
        submit(inTime, choice(question, 0)).andExpect(status().isOk());
        todayIs(MONDAY.plusDays(8));
        submit(late, tooLate, body(choice(question, 0))).andExpect(status().isBadRequest());
        // Already saved: a retry still gets its result
        submit(inTime, choice(question, 0)).andExpect(status().isOk());
    }

    // ---- General ----

    @Test
    void refusedSubmissionsSaveNothing() throws Exception {
        Question question = newMcq(category, 1);
        String uuid = uuidOf(start(TRAINING));
        Question other = newMcq(category, 1);

        submit(uuid, choice(other, 0)).andExpect(status().isBadRequest());
        submit(uuid, choice(question, 0), choice(question, 0)).andExpect(status().isBadRequest());
        submit(uuid, "{\"questionUuid\":\"%s\",\"selectedOptionUuids\":[\"%s\"]}"
                .formatted(question.getUuid(), optionsOf(other).get(0).getUuid())).andExpect(status().isBadRequest());
        submit(student, uuid, "{}").andExpect(status().isBadRequest());
        submit(student, uuid, "{\"finishedAt\":\"yesterday\",\"answers\":[]}").andExpect(status().isBadRequest());
        submit("qs-unknown", choice(question, 0)).andExpect(status().isNotFound());
        submit(newStudent(tenant), uuid, body(choice(question, 0))).andExpect(status().isNotFound());

        assertThat(session(uuid).getStatus().name()).isEqualTo("IN_PROGRESS");
        submit(uuid, choice(question, 0)).andExpect(status().isOk()).andExpect(jsonPath("$.correctAnswers").value(1));
    }

    /** Reading must stay constant. Only the writes may grow with the number of questions. */
    @Test
    void numberOfReadsDoesNotDependOnTheNumberOfQuestions() throws Exception {
        long small = readsToSubmitExam(2);
        todayIs(MONDAY.plusWeeks(1));
        assertThat(readsToSubmitExam(10)).isEqualTo(small);
    }

    private long readsToSubmitExam(int count) throws Exception {
        Question[] questions = new Question[count];
        String[] answers = new String[count];
        for (int i = 0; i < count; i++) {
            questions[i] = i % 2 == 0 ? newMcq(category, 1) : written("42", 1, GradingStrategy.EXACT_MATCH);
            answers[i] = i % 2 == 0 ? choice(questions[i], 0) : text(questions[i], "42");
        }
        newWeeklyQuiz(LocalDate.now(clock), questions);
        String uuid = uuidOf(start(WEEKLY).andExpect(jsonPath("$.questions", hasSize(count))));
        // Writes go through the entity counters, so what is left is the reads (and id sequences, in blocks of 50)
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        submit(uuid, answers).andExpect(jsonPath("$.correctAnswers").value(count));
        long reads = statistics.getQueryExecutionCount() + statistics.getEntityFetchCount()
                + statistics.getCollectionFetchCount();
        statistics.setStatisticsEnabled(false);
        assertThat(reads).isPositive();
        return reads;
    }

    // ---- Helpers ----

    private ResultActions submit(String uuid, String... answers) throws Exception {
        return submit(student, uuid, body(answers));
    }

    private ResultActions send(String uuid, String fields, Question question) throws Exception {
        return submit(student, uuid, "{%s,\"answers\":[%s]}".formatted(fields, choice(question, 0)));
    }

    private ResultActions submit(User user, String uuid, String json) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/quiz-sessions/" + uuid + "/submission")
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_CREATE))))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String body(String... answers) {
        return "{\"answers\":[" + String.join(",", answers) + "]}";
    }

    /** @param chosen positions of the chosen options; the right ones come first */
    private String choice(Question question, int... chosen) {
        List<QuestionOption> options = optionsOf(question);
        String uuids = Arrays.stream(chosen)
                .mapToObj(i -> "\"" + options.get(i).getUuid() + "\"").collect(Collectors.joining(","));
        return "{\"questionUuid\":\"%s\",\"selectedOptionUuids\":[%s],\"timeSpentSeconds\":0}"
                .formatted(question.getUuid(), uuids);
    }

    private static String text(Question question, String answer) {
        return "{\"questionUuid\":\"%s\",\"answerText\":\"%s\"}".formatted(question.getUuid(), answer);
    }

    private List<QuestionOption> optionsOf(Question question) {
        return optionRepository.findByQuestion_IdIn(List.of(question.getId())).stream()
                .sorted(Comparator.comparing(QuestionOption::getId)).toList();
    }

    private Question written(String reference, int points, GradingStrategy strategy) {
        Question question = newWritten(category);
        question.getWrittenAnswerConfig().setReferenceAnswer(reference);
        question.getWrittenAnswerConfig().setMaxScore(BigDecimal.valueOf(points));
        question.getWrittenAnswerConfig().setGradingStrategy(strategy);
        return questionRepository.save(question);
    }

    private Student reload(Student owner) {
        return studentRepository.findById(owner.getId()).orElseThrow();
    }

    private QuizSession session(String uuid) {
        return sessionRepository.findByUuidAndUser_IdAndIsDeletedFalse(uuid, student.getId()).orElseThrow();
    }

    private List<XpEvent> xpEvents() {
        return xpEventRepository.findAll().stream()
                .filter(event -> event.getStudent().getId().equals(student.getId())).toList();
    }

    private UserQuestionStatistics statistics(Question question) {
        return statisticsRepository.findByUser_IdAndQuestion_IdIn(student.getId(), List.of(question.getId())).get(0);
    }
}
