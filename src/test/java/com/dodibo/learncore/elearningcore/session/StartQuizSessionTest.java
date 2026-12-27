package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatistics;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository;
import com.dodibo.learncore.elearningcore.bookmark.Bookmark;
import com.dodibo.learncore.elearningcore.bookmark.BookmarkRepository;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizQuestion;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizQuestionRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.lesson.LessonQuestion;
import com.dodibo.learncore.elearningcore.lesson.LessonQuestionRepository;
import com.dodibo.learncore.elearningcore.lesson.LessonRepository;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.QuestionRepository;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import com.dodibo.learncore.elearningcore.question.enums.AnswerFormat;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizQuestion;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizQuestionRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizRepository;
import com.dodibo.learncore.permission.PermissionCodes;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.User;
import com.dodibo.learncore.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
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
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Not transactional, so that each request reads the database as in production. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StartQuizSessionTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);

    @Autowired MockMvc mockMvc;
    @Autowired TenantRepository tenantRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired QuestionRepository questionRepository;
    @Autowired QuestionOptionRepository optionRepository;
    @Autowired BookmarkRepository bookmarkRepository;
    @Autowired UserQuestionStatisticsRepository statisticsRepository;
    @Autowired DailyQuizRepository dailyQuizRepository;
    @Autowired DailyQuizQuestionRepository dailyQuizQuestionRepository;
    @Autowired WeeklyQuizRepository weeklyQuizRepository;
    @Autowired WeeklyQuizQuestionRepository weeklyQuizQuestionRepository;
    @Autowired LessonRepository lessonRepository;
    @Autowired LessonQuestionRepository lessonQuestionRepository;
    @Autowired QuizSessionRepository sessionRepository;
    @Autowired EntityManagerFactory entityManagerFactory;
    @MockitoBean Clock clock;

    private Tenant tenant;
    private Student student;
    private Category category;

    @BeforeEach
    void createStudent() {
        todayIs(MONDAY);
        tenant = newTenant();
        student = newStudent(tenant);
        category = newCategory(tenant, null);
    }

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
        newWeeklyQuiz(MONDAY.minusWeeks(1), past);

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

    private void todayIs(LocalDate date) {
        ZoneId zone = ZoneId.systemDefault();
        when(clock.getZone()).thenReturn(zone);
        when(clock.instant()).thenReturn(date.atTime(12, 0).atZone(zone).toInstant());
    }

    private ResultActions start(String fields) throws Exception {
        return start(student, fields);
    }

    private ResultActions start(User user, String fields) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/quiz-sessions")
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_CREATE))))
                .contentType(MediaType.APPLICATION_JSON).content("{" + fields + "}"));
    }

    private static String uuidOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.uuid");
    }

    private Tenant newTenant() {
        String slug = "tenant-" + UUID.randomUUID().toString().substring(0, 8);
        return tenantRepository.save(Tenant.builder().slug(slug).name(slug).build());
    }

    private Student newStudent(Tenant owner) {
        String name = UUID.randomUUID().toString();
        return userRepository.save(Student.builder().tenant(owner).username(name).email(name + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
    }

    private Category newCategory(Tenant owner, Category parent) {
        String slug = "category-" + UUID.randomUUID().toString().substring(0, 8);
        return categoryRepository.save(Category.builder().tenant(owner).parent(parent).name(slug).slug(slug).build());
    }

    /** Three options, the first {@code correctOptions} of which are right. */
    private Question newMcq(Category owner, int correctOptions) {
        Question question = questionRepository.save(question(owner, QuestionType.MCQ).build());
        for (int i = 0; i < 3; i++) {
            optionRepository.save(QuestionOption.builder()
                    .question(question).optionText("Option " + i).correct(i < correctOptions).build());
        }
        return question;
    }

    private Question newWritten(Category owner) {
        Question question = question(owner, QuestionType.STRUCTURAL).build();
        question.setWrittenAnswerConfig(WrittenAnswerConfig.builder().question(question).referenceAnswer("secret-42")
                .maxScore(BigDecimal.ONE).gradingStrategy(GradingStrategy.EXACT_MATCH)
                .answerFormat(AnswerFormat.NUMBER).build());
        return questionRepository.save(question);
    }

    private static Question.QuestionBuilder question(Category owner, QuestionType type) {
        return Question.builder().tenant(owner.getTenant()).category(owner).questionType(type)
                .difficultyLevel(DifficultyLevel.EASY).questionText("Question").explanation("Because");
    }

    private UserQuestionStatistics statistics(Question question, int attempts, int repetitions) {
        return UserQuestionStatistics.builder().tenant(tenant).user(student).question(question)
                .attempts(attempts).sm2Repetitions(repetitions).build();
    }

    private void newDailyQuiz(LocalDate date, Question... questions) {
        DailyQuiz quiz = dailyQuizRepository.save(DailyQuiz.builder().tenant(tenant).quizDate(date).build());
        for (int i = 0; i < questions.length; i++) {
            dailyQuizQuestionRepository.save(DailyQuizQuestion.builder()
                    .dailyQuiz(quiz).question(questions[i]).displayOrder(i + 1).build());
        }
    }

    private void newWeeklyQuiz(LocalDate weekStart, Question... questions) {
        WeeklyQuiz quiz = weeklyQuizRepository.save(WeeklyQuiz.builder().tenant(tenant).weekStart(weekStart).build());
        for (int i = 0; i < questions.length; i++) {
            weeklyQuizQuestionRepository.save(WeeklyQuizQuestion.builder()
                    .weeklyQuiz(quiz).question(questions[i]).displayOrder(i + 1).build());
        }
    }

    private Lesson newLesson(int position, Question exercise) {
        Lesson lesson = lessonRepository.save(Lesson.builder().tenant(tenant).category(category)
                .title("Lesson").content("content").position(position).build());
        lessonQuestionRepository.save(LessonQuestion.builder()
                .lesson(lesson).question(exercise).displayOrder(1).build());
        return lesson;
    }
}
