package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.grading.Grade;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrade;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrader;
import com.dodibo.learncore.elearningcore.grading.ai.AiGradingException;
import com.dodibo.learncore.elearningcore.grading.ai.AiGradingTask;
import com.dodibo.learncore.elearningcore.question.GradingCriterion;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.student.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The queue is off here: each test decides when the AI grades. */
class AiGradingTest extends QuizTestSupport {

    private static final String WEEKLY = "\"sessionType\":\"WEEKLY\""; // the only quiz with written questions

    @Autowired AiAnswerGradingService gradingService;
    @Autowired QuizSessionAnswerRepository answerRepository;
    @Autowired StudentRepository studentRepository;
    @MockitoBean AiGrader aiGrader;

    private LocalDateTime now;

    @BeforeEach
    void startAtNoon() {
        nowIs(MONDAY.atTime(12, 0));
    }

    @Test
    void theQuizIsFinishedOnceTheLastAnswerIsGraded() throws Exception {
        Question mcq = newMcq(category, 1);
        Question essay = written("reference", 10, GradingStrategy.RUBRIC);
        Question open = written("reference", 5, GradingStrategy.AI);
        newWeeklyQuiz(MONDAY, mcq, essay, open);
        String uuid = uuidOf(start(WEEKLY));
        submit(uuid, choice(mcq, 0), text(essay, "first"), text(open, "second")).andExpect(status().isAccepted());
        verify(aiGrader, never()).grade(any()); // the student never waits for the AI
        List<Long> waiting = due();
        assertThat(waiting).hasSize(2);

        aiGives("7.5", "10");
        gradingService.grade(waiting.get(0));
        read(uuid, "result").andExpect(jsonPath("$.status").value("GRADING"));
        assertThat(xp()).isZero();

        aiGives("5", "5");
        gradingService.grade(waiting.get(1));
        // 13.5 points out of 16; 2 right answers, and 50 XP for the exam
        read(uuid, "result").andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.scorePercentage").value(84.38))
                .andExpect(jsonPath("$.correctAnswers").value(2))
                .andExpect(jsonPath("$.xpEarned").value(54))
                .andExpect(jsonPath("$.rank").value(1));
        nowIs(MONDAY.plusDays(8).atStartOfDay()); // the review opens
        read(uuid, "review").andExpect(jsonPath("$.items[0].myAnswer.feedback").isEmpty())
                .andExpect(jsonPath("$.items[1].myAnswer.feedback").value("Well done"))
                .andExpect(jsonPath("$.items[1].myAnswer.score").value(7.5))
                .andExpect(jsonPath("$.items[1].myAnswer.excluded").value(false));
        assertThat(xp()).isEqualTo(54);
        assertThat(statisticsRepository.findByUser_IdAndQuestion_IdIn(
                student.getId(), List.of(mcq.getId(), essay.getId(), open.getId())))
                .hasSize(3).allSatisfy(statistics -> assertThat(statistics.getAttempts()).isEqualTo(1));

        // Asked again by mistake: nothing is paid or earned twice
        waiting.forEach(gradingService::grade);
        verify(aiGrader, times(2)).grade(any());
        assertThat(xp()).isEqualTo(54);
    }

    @Test
    void theAiReceivesTheCriteriaAndNothingAboutTheStudent() throws Exception {
        Question essay = written("reference", 5, GradingStrategy.RUBRIC);
        essay.getWrittenAnswerConfig().setGradingInstructions("Be kind");
        essay.getWrittenAnswerConfig().getGradingCriteria().add(GradingCriterion.builder()
                .writtenAnswerConfig(essay.getWrittenAnswerConfig()).title("Idea").description("Says it")
                .score(new BigDecimal("5")).build());
        questionRepository.save(essay);
        Question open = written("other", 3, GradingStrategy.AI);
        submitExam(List.of(essay, open), text(essay, "my essay"), text(open, "my text"));
        aiGives("1", "5");
        due().forEach(gradingService::grade);

        ArgumentCaptor<AiGradingTask> tasks = ArgumentCaptor.forClass(AiGradingTask.class);
        verify(aiGrader, times(2)).grade(tasks.capture());
        AiGradingTask first = tasks.getAllValues().get(0);
        assertThat(first.answer()).isEqualTo("my essay");
        assertThat(first.instructions()).isEqualTo("Be kind");
        assertThat(first.criteria()).extracting(AiGradingTask.Criterion::title).containsExactly("Idea");
        // Without criteria, a single one compares with the reference
        assertThat(tasks.getAllValues().get(1).criteria()).singleElement()
                .satisfies(criterion -> assertThat(criterion.score()).isEqualByComparingTo("3"));
        assertThat(tasks.getAllValues().toString())
                .doesNotContain(student.getEmail(), student.getUsername(), student.getUuid());
    }

    @Test
    void aFailureIsTriedAgainLaterAndLater() throws Exception {
        Question essay = written("reference", 5, GradingStrategy.RUBRIC);
        String uuid = submitExam(List.of(essay), text(essay, "essay"));
        Long answer = due().get(0);
        when(aiGrader.grade(any())).thenThrow(new AiGradingException("down"));

        gradingService.grade(answer);
        assertThat(due()).isEmpty();
        gradingService.grade(answer); // too early: ignored
        verify(aiGrader, times(1)).grade(any());
        nowIs(now.plusMinutes(1));
        gradingService.grade(answer);
        nowIs(now.plusMinutes(1));
        assertThat(due()).isEmpty();
        nowIs(now.plusMinutes(1));
        assertThat(due()).containsExactly(answer);

        aiGives("5", "5");
        gradingService.grade(answer);
        read(uuid, "result").andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.scorePercentage").value(100.0));
    }

    @Test
    void anAnswerThatCannotBeGradedIsExcludedAfterADay() throws Exception {
        Question mcq = newMcq(category, 1);
        Question essay = written("reference", 5, GradingStrategy.RUBRIC);
        String uuid = submitExam(List.of(mcq, essay), choice(mcq, 0), text(essay, "essay"));
        giveUpOn(due().get(0));

        // The essay is worth nothing instead of 0 out of 5
        read(uuid, "result").andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.scorePercentage").value(100.0))
                .andExpect(jsonPath("$.xpEarned").value(52));
        nowIs(MONDAY.plusDays(8).atStartOfDay()); // the review opens
        read(uuid, "review").andExpect(jsonPath("$.items[1].myAnswer.excluded").value(true))
                .andExpect(jsonPath("$.items[1].myAnswer.correct").isEmpty())
                .andExpect(jsonPath("$.items[1].myAnswer.score").isEmpty());
        assertThat(statisticsRepository.findByUser_IdAndQuestion_IdIn(student.getId(), List.of(essay.getId())))
                .isEmpty();
    }

    @Test
    void aQuizWithoutAnyGradedAnswerHasNoScore() throws Exception {
        Question essay = written("reference", 5, GradingStrategy.RUBRIC);
        String uuid = submitExam(List.of(essay), text(essay, "essay"));
        giveUpOn(due().get(0));
        read(uuid, "result").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADED"))
                .andExpect(jsonPath("$.scorePercentage").isEmpty())
                .andExpect(jsonPath("$.rank").isEmpty())
                .andExpect(jsonPath("$.xpEarned").value(50));
    }

    @Test
    void keywordAnswersAreGradedOnTheSpot() throws Exception {
        Question question = written("médiane", 1, GradingStrategy.KEYWORD_MATCH);
        question.getWrittenAnswerConfig().getGradingCriteria().add(GradingCriterion.builder()
                .writtenAnswerConfig(question.getWrittenAnswerConfig()).title("Word").description("d")
                .score(BigDecimal.ONE).keywords(Set.of("médiane")).build());
        questionRepository.save(question);
        newWeeklyQuiz(MONDAY, question);
        submit(uuidOf(start(WEEKLY)), text(question, "La mediane")).andExpect(status().isOk())
                .andExpect(jsonPath("$.scorePercentage").value(100.0));
        verify(aiGrader, never()).grade(any());
    }

    // ---- Helpers ----

    private String submitExam(List<Question> questions, String... answers) throws Exception {
        newWeeklyQuiz(MONDAY, questions.toArray(Question[]::new));
        String uuid = uuidOf(start(WEEKLY));
        submit(uuid, answers).andExpect(status().isAccepted());
        return uuid;
    }

    private void giveUpOn(Long answer) {
        when(aiGrader.grade(any())).thenThrow(new AiGradingException("down"));
        LocalDateTime start = now;
        for (int i = 1; i <= AiAnswerGradingService.MAX_ATTEMPTS; i++) {
            assertThat(answerRepository.findById(answer).orElseThrow().isExcluded()).isFalse();
            nowIs(answerRepository.findById(answer).orElseThrow().getNextGradingAt());
            gradingService.grade(answer);
        }
        assertThat(answerRepository.findById(answer).orElseThrow().isExcluded()).isTrue();
        assertThat(now).isBetween(start.plusHours(23), start.plusHours(25));
        assertThat(due()).isEmpty();
    }

    private void aiGives(String score, String maxScore) {
        doReturn(new AiGrade(
                Grade.ofPoints(new BigDecimal(score), new BigDecimal(maxScore)), "Well done")).when(aiGrader).grade(any());
    }

    /** Only this student's: the database is shared by the tests. */
    private List<Long> due() {
        List<Long> mine = sessionRepository.findAll().stream()
                .filter(session -> session.getUser().getId().equals(student.getId()))
                .flatMap(session -> answerRepository.findAllForReview(session.getId()).stream())
                .map(QuizSessionAnswer::getId).toList();
        return answerRepository.findIdsToGrade(now, Limit.of(1000)).stream().filter(mine::contains).toList();
    }

    private void nowIs(LocalDateTime moment) {
        now = moment;
        when(clock.instant()).thenReturn(moment.atZone(ZoneId.systemDefault()).toInstant());
    }

    private int xp() {
        return studentRepository.findById(student.getId()).orElseThrow().getXp();
    }

    private ResultActions read(String uuid, String page) throws Exception {
        return mockMvc.perform(get(ApiPaths.BASE + "/quiz-sessions/" + uuid + "/" + page)
                .with(authentication(new UsernamePasswordAuthenticationToken(student, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_READ)))));
    }
}
