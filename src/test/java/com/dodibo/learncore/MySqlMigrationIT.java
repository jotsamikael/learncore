package com.dodibo.learncore;

import com.dodibo.learncore.notification.DevicePlatform;
import com.dodibo.learncore.notification.NotificationService;
import com.dodibo.learncore.notification.StudentDevice;
import com.dodibo.learncore.notification.StudentDeviceRepository;
import java.time.LocalDateTime;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizQuestion;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizQuestionRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizQuestionService;
import com.dodibo.learncore.elearningcore.daily_quiz.dto.AssignDailyQuizQuestionRequest;
import com.dodibo.learncore.elearningcore.category.StudentCategoryService;
import com.dodibo.learncore.elearningcore.category.dto.StudentCategoryResponse;
import com.dodibo.learncore.elearningcore.home.StudentHomeService;
import com.dodibo.learncore.elearningcore.lesson.LessonPathService;
import com.dodibo.learncore.elearningcore.weekly_quiz.CurrentExamService;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizQuestion;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizQuestionRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.dto.ExamStatus;
import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.user.User;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import com.dodibo.learncore.elearningcore.grading.Grade;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrade;
import com.dodibo.learncore.elearningcore.grading.ai.AiGrader;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.WrittenAnswerConfig;
import com.dodibo.learncore.elearningcore.question.enums.GradingStrategy;
import com.dodibo.learncore.elearningcore.session.AiAnswerGradingService;
import com.dodibo.learncore.elearningcore.session.QuizSessionAnswerRepository;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import org.springframework.data.domain.Limit;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.math.BigDecimal;
import java.util.ArrayList;
import com.dodibo.learncore.elearningcore.question.QuestionRepository;
import com.dodibo.learncore.elearningcore.competency.StudentCompetencyService;
import com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpService;
import com.dodibo.learncore.elearningcore.follow_up.dto.FindFollowUpQuery;
import com.dodibo.learncore.elearningcore.follow_up.dto.FollowUpStatus;
import com.dodibo.learncore.elearningcore.goal.StudentGoalService;
import com.dodibo.learncore.elearningcore.goal.dto.GoalRequest;
import com.dodibo.learncore.elearningcore.goal.dto.OfficialScoreRequest;
import com.dodibo.learncore.elearningcore.programme.DailyProgrammeService;
import com.dodibo.learncore.elearningcore.question_report.QuestionReportService;
import com.dodibo.learncore.elearningcore.question_report.dto.CloseReportsRequest;
import com.dodibo.learncore.elearningcore.question_report.dto.FindReportsQuery;
import com.dodibo.learncore.elearningcore.question_report.dto.ReportQuestionRequest;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportReason;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportStatus;
import com.dodibo.learncore.elearningcore.question.enums.DifficultyLevel;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.elearningcore.session.QuizResultService;
import com.dodibo.learncore.elearningcore.session.QuizSessionService;
import com.dodibo.learncore.elearningcore.session.dto.QuizResultResponse;
import com.dodibo.learncore.elearningcore.session.QuizSubmissionService;
import com.dodibo.learncore.elearningcore.session.dto.SubmitQuizRequest;
import com.dodibo.learncore.elearningcore.session.dto.StartQuizSessionRequest;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.session.enums.TrainingMode;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.lesson.LessonRepository;
import com.dodibo.learncore.elearningcore.leaderboard.StudentLeaderboardService;
import com.dodibo.learncore.elearningcore.leaderboard.enums.LeaderboardPeriod;
import com.dodibo.learncore.elearningcore.profile.StudentProfileService;
import com.dodibo.learncore.elearningcore.bookmark.BookmarkService;
import com.dodibo.learncore.elearningcore.bookmark.dto.CreateBookmarkRequest;
import com.dodibo.learncore.elearningcore.bookmark.dto.FindBookmarkQuery;
import com.dodibo.learncore.elearningcore.mini_game.MiniGame;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameRepository;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameService;
import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameStatsResponse;
import com.dodibo.learncore.elearningcore.mini_game.dto.SaveMiniGameResultRequest;
import com.dodibo.learncore.elearningcore.mini_game.enums.MiniGameType;
import com.dodibo.learncore.elearningcore.mini_game.enums.Operation;
import com.dodibo.learncore.staff.Staff;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentDataEraser;
import com.dodibo.learncore.user.UserService;
import com.dodibo.learncore.user.dto.DeleteAccountRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.UserRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Runs the Flyway migrations and MySQL-specific behaviour against a real MySQL server.
 * <p>
 * Opt-in, because it needs a MySQL server. It creates a throw-away database named
 * {@code learncore_it_<random>}, runs every migration on it, boots the app with
 * {@code ddl-auto=validate} (so entities and migrations must agree), runs the checks,
 * then drops that database. Other databases on the server are not touched.
 * <p>
 * Run with:
 * {@code mvnw test -Dskip.npm=true -Dtest=MySqlMigrationIT -Dit.mysql.url=jdbc:mysql://localhost:3306 -Dit.mysql.user=root -Dit.mysql.password=}
 */
@EnabledIfSystemProperty(named = "it.mysql.url", matches = ".+")
@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext
class MySqlMigrationIT {

    private static final String SERVER_URL = System.getProperty("it.mysql.url", "");
    private static final String USER = System.getProperty("it.mysql.user", "root");
    private static final String PASSWORD = System.getProperty("it.mysql.password", "");
    private static final String DATABASE = "learncore_it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) throws Exception {
        execute("CREATE DATABASE " + DATABASE);
        registry.add("spring.datasource.url", () -> SERVER_URL + "/" + DATABASE);
        registry.add("spring.datasource.username", () -> USER);
        registry.add("spring.datasource.password", () -> PASSWORD);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @AfterAll
    static void dropDatabase() throws Exception {
        execute("DROP DATABASE IF EXISTS " + DATABASE);
    }

    private static void execute(String sql) throws Exception {
        try (Connection connection = DriverManager.getConnection(SERVER_URL + "/", USER, PASSWORD);
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    @Autowired Flyway flyway;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired TenantRepository tenantRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired LessonRepository lessonRepository;
    @Autowired DailyQuizRepository dailyQuizRepository;
    @Autowired UserRepository userRepository;
    @Autowired QuestionRepository questionRepository;
    @Autowired QuestionOptionRepository questionOptionRepository;
    @Autowired DailyQuizQuestionRepository dailyQuizQuestionRepository;
    @Autowired DailyQuizQuestionService dailyQuizQuestionService;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired QuizSessionService quizSessionService;
    @Autowired QuizSubmissionService quizSubmissionService;
    @Autowired QuizResultService quizResultService;
    @Autowired StudentHomeService studentHomeService;
    @Autowired LessonPathService lessonPathService;
    @Autowired WeeklyQuizRepository weeklyQuizRepository;
    @Autowired WeeklyQuizQuestionRepository weeklyQuizQuestionRepository;
    @Autowired CurrentExamService currentExamService;
    @Autowired StudentCategoryService studentCategoryService;
    @Autowired MiniGameService miniGameService;
    @Autowired StudentLeaderboardService studentLeaderboardService;
    @Autowired StudentProfileService studentProfileService;
    @Autowired BookmarkService bookmarkService;
    @Autowired QuestionReportService questionReportService;
    @Autowired StudentCompetencyService studentCompetencyService;
    @Autowired StudentGoalService studentGoalService;
    @Autowired DailyProgrammeService dailyProgrammeService;
    @Autowired StudentFollowUpService studentFollowUpService;
    @Autowired UserService userService;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired MiniGameRepository miniGameRepository;
    @Autowired StudentDeviceRepository studentDeviceRepository;
    @Autowired NotificationService notificationService;
    @Autowired AiAnswerGradingService aiAnswerGradingService;
    @Autowired QuizSessionAnswerRepository quizSessionAnswerRepository;
    @MockitoBean AiGrader aiGrader;

    @Test
    void allMigrationsAppliedAndEntitiesValidate() {
        // Reaching this point means Hibernate's ddl-auto=validate accepted the migrated schema.
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("20");
        assertThat(flyway.info().pending()).isEmpty();
    }

    @Test
    void lessonPositionsShiftWithoutDuplicateKeyErrors() {
        Category category = newCategory();
        Long categoryId = category.getId();
        for (int position = 1; position <= 3; position++) {
            lessonRepository.save(lesson(category, position));
        }

        // The pre-fix query had no ORDER BY: MySQL checks the (category_id, position) key row by row and fails.
        assertThatThrownBy(() -> jdbc.update(
                "UPDATE lesson SET position = position + 1 WHERE category_id = ? AND position >= 1", categoryId))
                .isInstanceOf(DataIntegrityViolationException.class);

        tx.executeWithoutResult(s -> lessonRepository.incrementPositionsFrom(categoryId, 1));
        assertThat(positions(categoryId)).containsExactly(2, 3, 4);

        tx.executeWithoutResult(s -> lessonRepository.decrementPositionsAbove(categoryId, 1));
        assertThat(positions(categoryId)).containsExactly(1, 2, 3);
    }

    @Test
    void duplicateDailyQuizForSameDateIsRejectedByTheDatabase() {
        Tenant tenant = newCategory().getTenant();
        LocalDate date = LocalDate.of(2026, 1, 15);
        dailyQuizRepository.saveAndFlush(DailyQuiz.builder().tenant(tenant).quizDate(date).build());

        assertThatThrownBy(() -> dailyQuizRepository.saveAndFlush(
                DailyQuiz.builder().tenant(tenant).quizDate(date).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void studentSavedLikeRegistrationIsStoredAsFree() {
        Student student = userRepository.saveAndFlush(Student.builder()
                .tenant(newCategory().getTenant())
                .firstname("Test")
                .lastname("Student")
                .email("student-" + UUID.randomUUID() + "@test.local")
                .username("student")
                .password("x")
                .accountLocked(true)
                .roles(List.of())
                .build());

        String subscription = jdbc.queryForObject(
                "SELECT subscription_type FROM students WHERE id = ?", String.class, student.getId());
        assertThat(subscription).isEqualTo("FREE");
    }

    @Test
    void emailIsUniquePerTenantAndAmongPlatformUsers() {
        String email = "shared-" + UUID.randomUUID() + "@test.local";
        Tenant first = newCategory().getTenant();
        Tenant second = newCategory().getTenant();

        for (Tenant tenant : new Tenant[]{first, second, null}) {
            userRepository.saveAndFlush(staff(tenant, email));
            assertThatThrownBy(() -> userRepository.saveAndFlush(staff(tenant, email)))
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
        assertThat(userRepository.findAllByEmailIgnoreCase(email)).hasSize(3);
    }

    /** Needs a real MySQL server: whether a waiting request sees the other's session depends on its isolation level. */
    @Test
    void simultaneousStartsAndSubmissionsCountOnce() throws Exception {
        Category category = newCategory();
        Tenant tenant = category.getTenant();
        Student student = userRepository.saveAndFlush(Student.builder().tenant(tenant).username("student")
                .email(UUID.randomUUID() + "@test.local").password("x").roles(List.of()).activated(true).build());
        Question question = questionRepository.save(Question.builder().tenant(tenant).category(category)
                .questionType(QuestionType.MCQ).difficultyLevel(DifficultyLevel.EASY).questionText("?").build());
        QuestionOption right = questionOptionRepository.save(
                QuestionOption.builder().question(question).optionText("A").correct(true).build());
        DailyQuiz quiz = dailyQuizRepository.save(DailyQuiz.builder().tenant(tenant).quizDate(LocalDate.now()).build());
        dailyQuizQuestionRepository.save(DailyQuizQuestion.builder()
                .dailyQuiz(quiz).question(question).displayOrder(1).build());

        Callable<String> start = () -> {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(student, null, List.of()));
            return quizSessionService.startSession(
                    new StartQuizSessionRequest(SessionType.DAILY, null, null, null, null, null, null)).uuid();
        };
        String sessionUuid;
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            Set<String> uuids = new HashSet<>();
            for (Future<String> result : pool.invokeAll(Collections.nCopies(6, start))) {
                uuids.add(result.get());
            }
            assertThat(uuids).hasSize(1);
            sessionUuid = uuids.iterator().next();
        }

        SubmitQuizRequest submission = new SubmitQuizRequest(null, 5, null, List.of(
                new SubmitQuizRequest.Answer(question.getUuid(), Set.of(right.getUuid()), null, 5)));
        Callable<Integer> submit = () -> {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(student, null, List.of()));
            return quizSubmissionService.submit(sessionUuid, submission).xpEarned();
        };
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<Integer> result : pool.invokeAll(Collections.nCopies(6, submit))) {
                assertThat(result.get()).isEqualTo(12);
            }
        }
        assertThat(jdbc.queryForObject("SELECT xp FROM students WHERE id = ?", Integer.class, student.getId()))
                .isEqualTo(12);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM xp_events WHERE student_id = ?", Integer.class,
                student.getId())).isEqualTo(1);

        var profile = as(student, studentProfileService::getProfile);
        assertThat(profile.sessionsToday()).isEqualTo(1);
        assertThat(profile.studySeconds()).isBetween(0L, 5L); // never more than what really passed
        assertThat(profile.mastery()).hasSize(1);
        assertThat(profile.mastery().getFirst().percentage()).isEqualByComparingTo("100");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(student, null, List.of()));
        QuizResultResponse quizResult = quizResultService.getResult(sessionUuid);
        assertThat(quizResult.rank()).isEqualTo(1);
        assertThat(quizResult.participants()).isEqualTo(1);
        assertThat(quizResult.byCategory()).containsExactly(
                new QuizResultResponse.CategoryResult(category.getUuid(), category.getName(), 1, 1));
        assertThat(quizResultService.getReview(sessionUuid).items().get(0).myAnswer().correct()).isTrue();

        StudentHomeResponse home = studentHomeService.getHome();
        assertThat(home.xp()).isEqualTo(12);
        assertThat(home.streak().days()).isEqualTo(1);
        assertThat(home.streak().activeDates()).containsExactly(LocalDate.now());
        assertThat(home.dailyQuiz().completed()).isTrue();
        assertThat(home.lastActivity().sessionUuid()).isEqualTo(sessionUuid);

        assertThat(studentCategoryService.getCategories()).containsExactly(new StudentCategoryResponse(
                category.getUuid(), category.getName(), category.getSlug(), null, null, 0, 0, 0, 0));

        // Once the question is in a competency, its results still count for the subject
        Category competency = categoryRepository.save(Category.builder().tenant(category.getTenant()).name("Skill")
                .slug("skill").parent(category).competency(true).build());
        Question moved = questionRepository.findAll().stream()
                .filter(q -> q.getCategory().getId().equals(category.getId())).findFirst().orElseThrow();
        moved.setCategory(competency);
        questionRepository.save(moved);
        assertThat(quizResultService.getResult(sessionUuid).byCategory())
                .extracting(QuizResultResponse.CategoryResult::categoryUuid).containsExactly(category.getUuid());
        assertThat(studentProfileService.getProfile().mastery()).extracting("categoryUuid")
                .containsExactly(category.getUuid());
        assertThat(studentCompetencyService.getCompetencies()).singleElement().satisfies(subject -> {
            assertThat(subject.categoryUuid()).isEqualTo(category.getUuid());
            assertThat(subject.competencies()).extracting("uuid", "answeredQuestions")
                    .containsExactly(tuple(competency.getUuid(), 1L));
        });
        assertThat(studentCategoryService.getCategories()).hasSize(1);
        assertThat(studentHomeService.getHome().lastActivity().sessionUuid()).isEqualTo(sessionUuid);

        // Training goes through the drawing query, whose SQL differs between H2 and MySQL
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(student, null, List.of()));
        try {
            for (TrainingMode mode : TrainingMode.values()) {
                StartQuizSessionRequest request = new StartQuizSessionRequest(
                        SessionType.TRAINING, null, category.getUuid(), mode, DifficultyLevel.EASY, 5, null);
                if (mode == TrainingMode.RANDOM) {
                    assertThat(quizSessionService.startSession(request).questions()).hasSize(1);
                } else {
                    assertThatThrownBy(() -> quizSessionService.startSession(request))
                            .isInstanceOf(ResourceNotFoundException.class);
                }
            }
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void currentExamCountsItsQuestions() {
        Category category = newCategory();
        WeeklyQuiz exam = weeklyQuizRepository.save(
                WeeklyQuiz.builder().tenant(category.getTenant()).weekStart(LocalDate.now()).build());
        weeklyQuizQuestionRepository.save(WeeklyQuizQuestion.builder()
                .weeklyQuiz(exam).question(newMcq(category)).displayOrder(1).build());
        try {
            var current = as(newStudent(category.getTenant()), currentExamService::getCurrentExam);
            assertThat(current.questionCount()).isEqualTo(1);
            assertThat(current.myStatus()).isEqualTo(ExamStatus.NOT_STARTED);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void simultaneousLessonCompletionsEarnXpOnce() throws Exception {
        Category category = newCategory();
        Student student = newStudent(category.getTenant());
        String uuid = lessonRepository.save(lesson(category, 1)).getUuid();
        Callable<Integer> complete = () -> as(student, () -> lessonPathService.completeLesson(uuid).xpEarned());

        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<Integer> result : pool.invokeAll(Collections.nCopies(6, complete))) {
                assertThat(result.get()).isEqualTo(10);
            }
        }
        assertThat(jdbc.queryForObject("SELECT xp FROM students WHERE id = ?", Integer.class, student.getId()))
                .isEqualTo(10);
    }

    /** Two students complete the same lesson, one of them a second lesson too. */
    @Test
    void leaderboardRanksByXp() {
        Category category = newCategory();
        Student first = newStudent(category.getTenant());
        Student second = newStudent(category.getTenant());
        String lesson = lessonRepository.save(lesson(category, 1)).getUuid();
        String nextLesson = lessonRepository.save(lesson(category, 2)).getUuid();
        try {
            as(second, () -> lessonPathService.completeLesson(lesson));
            as(first, () -> lessonPathService.completeLesson(lesson));
            as(first, () -> lessonPathService.completeLesson(nextLesson));
            for (LeaderboardPeriod period : LeaderboardPeriod.values()) {
                var leaderboard = as(second, () -> studentLeaderboardService.getLeaderboard(period));
                assertThat(leaderboard.top()).extracting("username", "rank", "xp").containsExactly(
                        tuple(first.getUsername(), 1L, 20L), tuple(second.getUsername(), 2L, 10L));
                assertThat(leaderboard.me().rank()).isEqualTo(2);
                assertThat(leaderboard.me().xpToNextRank()).isEqualTo(10);
            }
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void simultaneousDeletionsRemoveTheAccountAndItsDataOnly() throws Exception {
        Category category = newCategory();
        Tenant tenant = category.getTenant();
        Question question = newMcq(category);
        QuestionOption right = questionOptionRepository.save(
                QuestionOption.builder().question(question).optionText("A").correct(true).build());
        DailyQuiz quiz = dailyQuizRepository.save(DailyQuiz.builder().tenant(tenant).quizDate(LocalDate.now()).build());
        dailyQuizQuestionRepository.save(DailyQuizQuestion.builder()
                .dailyQuiz(quiz).question(question).displayOrder(1).build());
        Student leaving = newStudent(tenant);
        leaving.setPassword(passwordEncoder.encode("password1"));
        leaving = userRepository.saveAndFlush(leaving);
        Student staying = newStudent(tenant);
        for (Student student : List.of(leaving, staying)) {
            as(student, () -> bookmarkService.createBookmark(new CreateBookmarkRequest(question.getUuid())));
            String session = as(student, () -> quizSessionService.startSession(
                    new StartQuizSessionRequest(SessionType.DAILY, null, null, null, null, null, null)).uuid());
            as(student, () -> quizSubmissionService.submit(session, new SubmitQuizRequest(null, 5, null, List.of(
                    new SubmitQuizRequest.Answer(question.getUuid(), Set.of(right.getUuid()), null, 5)))));
        }
        SecurityContextHolder.clearContext();

        Student caller = leaving;
        Callable<Boolean> delete = () -> as(caller, () -> {
            userService.deleteMyAccount(new DeleteAccountRequest("password1"));
            return true;
        });
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            for (Future<Boolean> result : pool.invokeAll(Collections.nCopies(4, delete))) {
                assertThat(result.get()).isTrue();
            }
        }
        assertThat(userRepository.existsById(leaving.getId())).isFalse();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM quiz_session WHERE user_id = ?", Integer.class,
                staying.getId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bookmark WHERE user_id = ?", Integer.class,
                staying.getId())).isEqualTo(1);
    }

    @Test
    void notifiesEachStudentOnceEvenFromTwoServers() throws Exception {
        Category category = newCategory();
        DailyQuiz quiz = newDailyQuiz(category);
        Student student = newStudent(category.getTenant());
        // Two different phones: Firebase tokens are case-sensitive
        for (String token : List.of("Token-" + student.getUuid(), "token-" + student.getUuid())) {
            studentDeviceRepository.saveAndFlush(StudentDevice.builder().student(student).token(token)
                    .platform(DevicePlatform.ANDROID).registeredAt(LocalDateTime.now()).build());
        }
        assertThat(studentDeviceRepository.findForDailyQuiz(quiz.getId())).hasSize(1);

        try (ExecutorService servers = Executors.newFixedThreadPool(2)) {
            for (Future<?> run : List.of(servers.submit(notificationService::remindOfDailyQuiz),
                    servers.submit(notificationService::remindOfDailyQuiz))) {
                run.get(20, TimeUnit.SECONDS);
            }
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sent_notifications WHERE student_id = ?",
                Integer.class, student.getId())).isEqualTo(1);
        assertThat(studentDeviceRepository.findForDailyQuiz(quiz.getId())).isEmpty();
        assertThat(studentDeviceRepository.findForExamOpening(0L)).isEmpty();
        assertThat(studentDeviceRepository.findForExamResults(0L)).isEmpty();
    }

    /** Whichever answer is saved last must see the others, or the quiz would never be finished. */
    @Test
    void answersGradedAtTheSameTimeFinishTheQuizOnce() throws Exception {
        when(aiGrader.grade(any())).thenReturn(new AiGrade(Grade.allOrNothing(true, BigDecimal.ONE), "Très bien"));
        Category category = newCategory();
        Student student = newStudent(category.getTenant());
        WeeklyQuiz exam = weeklyQuizRepository.save(
                WeeklyQuiz.builder().tenant(category.getTenant()).weekStart(LocalDate.now()).build());
        List<SubmitQuizRequest.Answer> answers = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            Question essay = Question.builder().tenant(category.getTenant()).category(category)
                    .questionType(QuestionType.ESSAY).difficultyLevel(DifficultyLevel.EASY).questionText("?").build();
            essay.setWrittenAnswerConfig(WrittenAnswerConfig.builder().question(essay).referenceAnswer("r")
                    .maxScore(BigDecimal.ONE).gradingStrategy(GradingStrategy.AI).build());
            essay = questionRepository.save(essay);
            weeklyQuizQuestionRepository.save(WeeklyQuizQuestion.builder()
                    .weeklyQuiz(exam).question(essay).displayOrder(i).build());
            answers.add(new SubmitQuizRequest.Answer(essay.getUuid(), null, "essay", 5));
        }
        String session = as(student, () -> quizSessionService.startSession(
                new StartQuizSessionRequest(SessionType.WEEKLY, null, null, null, null, null, null)).uuid());
        assertThat(as(student, () -> quizSubmissionService.submit(session,
                new SubmitQuizRequest(null, 5, null, answers))).status()).isEqualTo(SessionStatus.GRADING);
        SecurityContextHolder.clearContext();

        List<Long> waiting = quizSessionAnswerRepository.findIdsToGrade(LocalDateTime.now().plusSeconds(1), Limit.of(100));
        assertThat(waiting).hasSize(4);
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            List<Future<?>> runs = new ArrayList<>();
            for (int i = 0; i < 8; i++) { // each answer twice
                Long id = waiting.get(i % 4);
                runs.add(pool.submit(() -> aiAnswerGradingService.grade(id)));
            }
            for (Future<?> run : runs) {
                run.get(20, TimeUnit.SECONDS);
            }
        }
        QuizResultResponse result = as(student, () -> quizResultService.getResult(session));
        SecurityContextHolder.clearContext();
        assertThat(result.status()).isEqualTo(SessionStatus.GRADED);
        assertThat(result.scorePercentage()).isEqualByComparingTo("100");
        assertThat(result.xpEarned()).isEqualTo(58);
        assertThat(jdbc.queryForObject("SELECT xp FROM students WHERE id = ?", Integer.class, student.getId()))
                .isEqualTo(58);
    }

    /** Fails when a new table points to a student and StudentDataEraser does not empty it. */
    @Test
    void accountDeletionCoversEveryTableOfAStudent() {
        List<String> tables = jdbc.queryForList("""
                SELECT DISTINCT CONCAT('DELETE FROM ', table_name, ' WHERE ') FROM information_schema.key_column_usage
                WHERE table_schema = DATABASE() AND table_name <> 'staff' AND referenced_table_name IN
                      ('users', 'students', 'quiz_session', 'quiz_session_answers')""", String.class);
        assertThat(tables).hasSizeGreaterThan(10).allSatisfy(start ->
                assertThat(StudentDataEraser.DELETES).anyMatch(delete -> delete.startsWith(start)));
    }

    @Test
    void simultaneousBookmarksSaveTheQuestionOnce() throws Exception {
        Category category = newCategory();
        Student student = newStudent(category.getTenant());
        CreateBookmarkRequest request = new CreateBookmarkRequest(newMcq(category).getUuid());
        Callable<String> save = () -> as(student, () -> bookmarkService.createBookmark(request).uuid());

        Set<String> uuids = new HashSet<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<String> result : pool.invokeAll(Collections.nCopies(6, save))) {
                uuids.add(result.get());
            }
        }
        assertThat(uuids).hasSize(1);
        var page = as(student, () -> bookmarkService.getBookmarks(new FindBookmarkQuery()));
        SecurityContextHolder.clearContext();
        assertThat(page.getContent()).extracting("uuid", "categoryUuid")
                .containsExactly(tuple(uuids.iterator().next(), category.getUuid()));
    }

    @Test
    void simultaneousReportsOfAQuestionCountOnce() throws Exception {
        Category category = newCategory();
        newDailyQuiz(category);
        Student student = newStudent(category.getTenant());
        Staff staff = userRepository.saveAndFlush(staff(category.getTenant(), UUID.randomUUID() + "@test.local"));
        String question = as(student, () -> quizSessionService.startSession(
                new StartQuizSessionRequest(SessionType.DAILY, null, null, null, null, null, null))).questions().get(0).uuid();
        Callable<Boolean> report = () -> as(student, () -> {
            questionReportService.report(new ReportQuestionRequest(question, ReportReason.WRONG_ANSWER, "é"));
            return true;
        });
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<Boolean> result : pool.invokeAll(Collections.nCopies(6, report))) {
                assertThat(result.get()).isTrue();
            }
        }

        var page = as(staff, () -> questionReportService.getReportedQuestions(new FindReportsQuery()));
        assertThat(page.getContent()).extracting("questionUuid", "reportCount", "mainReason")
                .containsExactly(tuple(question, 1L, ReportReason.WRONG_ANSWER));
        page = as(staff, () -> {
            questionReportService.closeReports(question, new CloseReportsRequest(ReportStatus.RESOLVED));
            return questionReportService.getReportedQuestions(new FindReportsQuery());
        });
        SecurityContextHolder.clearContext();
        assertThat(page.getContent()).isEmpty();
    }

    @Test
    void simultaneousFirstCallsCreateOneProgramme() throws Exception {
        Category category = newCategory();
        Question question = newMcq(category);
        DailyQuiz quiz = dailyQuizRepository.save(
                DailyQuiz.builder().tenant(category.getTenant()).quizDate(LocalDate.now()).build());
        dailyQuizQuestionRepository.save(
                DailyQuizQuestion.builder().dailyQuiz(quiz).question(question).displayOrder(1).build());
        Student student = newStudent(category.getTenant());
        Callable<String> open = () -> as(student, () -> {
            studentHomeService.getHome();
            return dailyProgrammeService.getToday().items().getFirst().uuid();
        });
        Set<String> uuids = new HashSet<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<String> result : pool.invokeAll(Collections.nCopies(6, open))) {
                uuids.add(result.get());
            }
        }
        assertThat(uuids).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM daily_programmes WHERE student_id = ?",
                Long.class, student.getId())).isEqualTo(1);
    }

    @Test
    void followUpQueriesRunOnMySql() throws Exception {
        Category category = newCategory();
        newMcq(category);
        Student student = newStudent(category.getTenant());
        lessonRepository.save(lesson(category, 1));
        as(student, () -> dailyProgrammeService.getToday());
        Staff staff = userRepository.save(Staff.builder().tenant(category.getTenant()).firstname("A").lastname("B")
                .email(UUID.randomUUID() + "@test.local").password("x").roles(List.of()).build());

        var followUp = as(staff, () -> studentFollowUpService.getFollowUp(new FindFollowUpQuery()));
        assertThat(followUp.students().getContent()).singleElement().satisfies(row -> {
            assertThat(row.status()).isEqualTo(FollowUpStatus.NO_GOAL);
            assertThat(row.programmeDaysDone()).isZero();
        });
        assertThat(as(staff, () -> studentFollowUpService.getProgress(student.getUuid())).recentQuizzes()).isEmpty();
    }

    @Test
    void simultaneousStartsGiveOneStartingTest() throws Exception {
        Category category = newCategory();
        newMcq(category);
        Student student = newStudent(category.getTenant());
        assertThat(as(student, () -> studentHomeService.getHome().diagnosticStatus())).isEqualTo(ExamStatus.NOT_STARTED);
        Callable<String> start = () -> as(student, () -> quizSessionService.startSession(
                new StartQuizSessionRequest(SessionType.DIAGNOSTIC, null, null, null, null, null, null)).uuid());
        Set<String> uuids = new HashSet<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<String> result : pool.invokeAll(Collections.nCopies(6, start))) {
                uuids.add(result.get());
            }
        }
        assertThat(uuids).hasSize(1);
        assertThat(as(student, () -> studentHomeService.getHome().diagnosticStatus())).isEqualTo(ExamStatus.IN_PROGRESS);
    }

    @Test
    void simultaneousGoalsAndScoresAreSavedOnce() throws Exception {
        Student student = newStudent(newCategory().getTenant());
        LocalDate today = LocalDate.now();
        Callable<Boolean> save = () -> as(student, () -> {
            studentGoalService.saveGoal(new GoalRequest(today, 400, 45, null));
            studentGoalService.saveOfficialScore(new OfficialScoreRequest(today, 412));
            return true;
        });
        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<Boolean> result : pool.invokeAll(Collections.nCopies(6, save))) {
                assertThat(result.get()).isTrue();
            }
        }
        for (String table : List.of("student_goals", "official_scores")) {
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE student_id = ?",
                    Long.class, student.getId())).isEqualTo(1);
        }
        assertThat(as(student, () -> studentHomeService.getHome().goal().daysLeft())).isZero();
    }

    @Test
    void simultaneousMiniGameResultsCountOnce() throws Exception {
        Tenant tenant = newCategory().getTenant();
        Student student = newStudent(tenant);
        String game = miniGameRepository.saveAndFlush(calculation(tenant).build()).getUuid();
        SaveMiniGameResultRequest request =
                new SaveMiniGameResultRequest(UUID.randomUUID().toString(), 12, 12, 15, 60, null);
        Callable<Boolean> save = () -> as(student,
                () -> miniGameService.saveResult(game, request).newRecord());

        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (Future<Boolean> result : pool.invokeAll(Collections.nCopies(6, save))) {
                assertThat(result.get()).isTrue();
            }
        }
        MiniGameStatsResponse stats = as(student, miniGameService::getStats);
        SecurityContextHolder.clearContext();
        assertThat(stats.gamesPlayed()).isEqualTo(1);
        assertThat(stats.totalDurationSeconds()).isEqualTo(60);
        assertThat(stats.games().getFirst().accuracyPercentage()).isEqualByComparingTo("80");
    }

    @Test
    void impossibleMiniGamesAreRejectedByTheDatabase() {
        Category category = newCategory();
        Tenant tenant = category.getTenant();
        for (MiniGame game : List.of(
                calculation(tenant).operations(null).build(),
                calculation(tenant).maxNumber(null).build(),
                calculation(tenant).category(category).build(),
                calculation(tenant).durationSeconds(0).build(),
                calculation(tenant).type(MiniGameType.SPEED_QUIZ).build())) {
            assertThatThrownBy(() -> miniGameRepository.saveAndFlush(game))
                    .hasStackTraceContaining("ck_mini_game_");
        }
        String uuid = miniGameRepository.saveAndFlush(calculation(tenant).build()).getUuid();
        assertThatThrownBy(() -> jdbc.update("UPDATE mini_games SET operations = 'ADDITION,POWER' WHERE uuid = ?", uuid))
                .hasStackTraceContaining("ck_mini_game_");
    }

    private static MiniGame.MiniGameBuilder calculation(Tenant tenant) {
        return MiniGame.builder().tenant(tenant).name("Calcul mental").type(MiniGameType.CALCULATION)
                .durationSeconds(60).operations(List.of(Operation.values())).maxNumber(20);
    }

    /** The student waits for the change to finish, then gets the added question. */
    @Test
    void studentStartingDuringAChangeGetsTheNewQuestions() throws Exception {
        Category category = newCategory();
        DailyQuiz quiz = newDailyQuiz(category);
        Staff staff = userRepository.saveAndFlush(staff(category.getTenant(), UUID.randomUUID() + "@test.local"));
        Student student = newStudent(category.getTenant());
        String added = newMcq(category).getUuid();

        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<Integer> start = readCommitted().execute(status -> {
                as(staff, () -> assign(quiz, added));
                Future<Integer> waiting = pool.submit(() -> as(student, this::startDaily));
                assertWaiting(waiting);
                return waiting;
            });
            assertThat(start.get(10, TimeUnit.SECONDS)).isEqualTo(2);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Staff wait for the first student's start to finish, then are refused. Other students do not wait. */
    @Test
    void quizCannotChangeWhileItsFirstStudentStartsIt() throws Exception {
        Category category = newCategory();
        DailyQuiz quiz = newDailyQuiz(category);
        Staff staff = userRepository.saveAndFlush(staff(category.getTenant(), UUID.randomUUID() + "@test.local"));
        Student first = newStudent(category.getTenant());
        Student second = newStudent(category.getTenant());
        String added = newMcq(category).getUuid();

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Object> change = readCommitted().execute(status -> {
                as(first, this::startDaily);
                assertThat(pool.submit(() -> as(second, this::startDaily))).succeedsWithin(Duration.ofSeconds(5));
                return pool.submit(() -> as(staff, () -> assign(quiz, added)));
            });
            assertThatThrownBy(() -> change.get(10, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(OperationNotPermittedException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Without a second student, whose finished start would be enough to refuse the change
        Category alone = newCategory();
        DailyQuiz unstarted = newDailyQuiz(alone);
        Staff otherStaff = userRepository.saveAndFlush(staff(alone.getTenant(), UUID.randomUUID() + "@test.local"));
        Student onlyStudent = newStudent(alone.getTenant());
        String late = newMcq(alone).getUuid();
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<Object> change = readCommitted().execute(status -> {
                as(onlyStudent, this::startDaily);
                Future<Object> waiting = pool.submit(() -> as(otherStaff, () -> assign(unstarted, late)));
                assertWaiting(waiting);
                return waiting;
            });
            assertThatThrownBy(() -> change.get(10, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(OperationNotPermittedException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private TransactionTemplate readCommitted() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return template;
    }

    private DailyQuiz newDailyQuiz(Category category) {
        DailyQuiz quiz = dailyQuizRepository.save(
                DailyQuiz.builder().tenant(category.getTenant()).quizDate(LocalDate.now()).build());
        dailyQuizQuestionRepository.save(DailyQuizQuestion.builder()
                .dailyQuiz(quiz).question(newMcq(category)).displayOrder(1).build());
        return quiz;
    }

    private Student newStudent(Tenant tenant) {
        String name = UUID.randomUUID().toString();
        return userRepository.saveAndFlush(Student.builder().tenant(tenant).username(name)
                .email(name + "@test.local").password("x").roles(List.of()).activated(true).build());
    }

    private int startDaily() {
        return quizSessionService.startSession(
                new StartQuizSessionRequest(SessionType.DAILY, null, null, null, null, null, null)).questions().size();
    }

    private Object assign(DailyQuiz quiz, String questionUuid) {
        return dailyQuizQuestionService.assignQuestion(
                new AssignDailyQuizQuestionRequest(quiz.getUuid(), questionUuid, null));
    }

    private static <T> T as(User user, Supplier<T> action) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));
        return action.get();
    }

    private static void assertWaiting(Future<?> future) {
        assertThatThrownBy(() -> future.get(700, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
    }

    private Question newMcq(Category category) {
        Question question = questionRepository.save(Question.builder().tenant(category.getTenant()).category(category)
                .questionType(QuestionType.MCQ).difficultyLevel(DifficultyLevel.EASY).questionText("?").build());
        questionOptionRepository.save(QuestionOption.builder().question(question).optionText("A").correct(true).build());
        return question;
    }

    private static Staff staff(Tenant tenant, String email) {
        return Staff.builder().tenant(tenant).firstname("Test").lastname("Staff").email(email)
                .password("x").roles(List.of()).build();
    }

    private Category newCategory() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Tenant tenant = tenantRepository.save(Tenant.builder()
                .slug("tenant-" + suffix)
                .name("Tenant " + suffix)
                .build());
        return categoryRepository.save(Category.builder()
                .tenant(tenant)
                .name("Category " + suffix)
                .slug("category-" + suffix)
                .build());
    }

    private static Lesson lesson(Category category, int position) {
        return Lesson.builder()
                .tenant(category.getTenant())
                .category(category)
                .title("Lesson " + position)
                .content("content")
                .position(position)
                .build();
    }

    private List<Integer> positions(Long categoryId) {
        return jdbc.queryForList(
                "SELECT position FROM lesson WHERE category_id = ? AND is_deleted = false ORDER BY position",
                Integer.class, categoryId);
    }
}
