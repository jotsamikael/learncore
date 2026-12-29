package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.config.ApiPaths;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatistics;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository;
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
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.tenant.TenantRepository;
import com.dodibo.learncore.user.User;
import com.dodibo.learncore.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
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
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Test data and requests shared by the quiz tests. Not transactional, so that each request reads the database as in production. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class QuizTestSupport {

    static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);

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

    Tenant tenant;
    Student student;
    Category category;

    @BeforeEach
    void createStudent() {
        todayIs(MONDAY);
        tenant = newTenant();
        student = newStudent(tenant);
        category = newCategory(tenant, null);
    }

    void todayIs(LocalDate date) {
        ZoneId zone = ZoneId.systemDefault();
        when(clock.getZone()).thenReturn(zone);
        when(clock.instant()).thenReturn(date.atTime(12, 0).atZone(zone).toInstant());
    }

    ResultActions start(String fields) throws Exception {
        return start(student, fields);
    }

    ResultActions start(User user, String fields) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/quiz-sessions")
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_CREATE))))
                .contentType(MediaType.APPLICATION_JSON).content("{" + fields + "}"));
    }

    static String uuidOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.uuid");
    }

    Tenant newTenant() {
        String slug = "tenant-" + UUID.randomUUID().toString().substring(0, 8);
        return tenantRepository.save(Tenant.builder().slug(slug).name(slug).build());
    }

    Student newStudent(Tenant owner) {
        String name = UUID.randomUUID().toString();
        return userRepository.save(Student.builder().tenant(owner).username(name).email(name + "@test.local")
                .password("x").roles(List.of()).activated(true).build());
    }

    Category newCategory(Tenant owner, Category parent) {
        String slug = "category-" + UUID.randomUUID().toString().substring(0, 8);
        return categoryRepository.save(Category.builder().tenant(owner).parent(parent).name(slug).slug(slug).build());
    }

    /** Three options, the first {@code correctOptions} of which are right. */
    Question newMcq(Category owner, int correctOptions) {
        Question question = questionRepository.save(question(owner, QuestionType.MCQ).build());
        for (int i = 0; i < 3; i++) {
            optionRepository.save(QuestionOption.builder()
                    .question(question).optionText("Option " + i).correct(i < correctOptions).build());
        }
        return question;
    }

    Question newWritten(Category owner) {
        Question question = question(owner, QuestionType.STRUCTURAL).build();
        question.setWrittenAnswerConfig(WrittenAnswerConfig.builder().question(question).referenceAnswer("secret-42")
                .maxScore(BigDecimal.ONE).gradingStrategy(GradingStrategy.EXACT_MATCH)
                .answerFormat(AnswerFormat.NUMBER).build());
        return questionRepository.save(question);
    }

    static Question.QuestionBuilder question(Category owner, QuestionType type) {
        return Question.builder().tenant(owner.getTenant()).category(owner).questionType(type)
                .difficultyLevel(DifficultyLevel.EASY).questionText("Question").explanation("Because");
    }

    UserQuestionStatistics statistics(Question question, int attempts, int repetitions) {
        return UserQuestionStatistics.builder().tenant(tenant).user(student).question(question)
                .attempts(attempts).sm2Repetitions(repetitions).build();
    }

    void newDailyQuiz(LocalDate date, Question... questions) {
        DailyQuiz quiz = dailyQuizRepository.save(DailyQuiz.builder().tenant(tenant).quizDate(date).build());
        for (int i = 0; i < questions.length; i++) {
            dailyQuizQuestionRepository.save(DailyQuizQuestion.builder()
                    .dailyQuiz(quiz).question(questions[i]).displayOrder(i + 1).build());
        }
    }

    void newWeeklyQuiz(LocalDate weekStart, Question... questions) {
        WeeklyQuiz quiz = weeklyQuizRepository.save(WeeklyQuiz.builder().tenant(tenant).weekStart(weekStart).build());
        for (int i = 0; i < questions.length; i++) {
            weeklyQuizQuestionRepository.save(WeeklyQuizQuestion.builder()
                    .weeklyQuiz(quiz).question(questions[i]).displayOrder(i + 1).build());
        }
    }

    Lesson newLesson(int position, Question exercise) {
        Lesson lesson = lessonRepository.save(Lesson.builder().tenant(tenant).category(category)
                .title("Lesson").content("content").position(position).build());
        lessonQuestionRepository.save(LessonQuestion.builder()
                .lesson(lesson).question(exercise).displayOrder(1).build());
        return lesson;
    }

    ResultActions submit(String uuid, String... answers) throws Exception {
        return submit(student, uuid, body(answers));
    }

    ResultActions submit(User user, String uuid, String json) throws Exception {
        return mockMvc.perform(post(ApiPaths.BASE + "/quiz-sessions/" + uuid + "/submission")
                .with(authentication(new UsernamePasswordAuthenticationToken(user, null,
                        AuthorityUtils.createAuthorityList(PermissionCodes.TENANT_SESSION_CREATE))))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    static String body(String... answers) {
        return "{\"answers\":[" + String.join(",", answers) + "]}";
    }

    /** @param chosen positions of the chosen options; the right ones come first */
    String choice(Question question, int... chosen) {
        List<QuestionOption> options = optionsOf(question);
        String uuids = Arrays.stream(chosen)
                .mapToObj(i -> "\"" + options.get(i).getUuid() + "\"").collect(Collectors.joining(","));
        return "{\"questionUuid\":\"%s\",\"selectedOptionUuids\":[%s],\"timeSpentSeconds\":0}"
                .formatted(question.getUuid(), uuids);
    }

    static String text(Question question, String answer) {
        return "{\"questionUuid\":\"%s\",\"answerText\":\"%s\"}".formatted(question.getUuid(), answer);
    }

    List<QuestionOption> optionsOf(Question question) {
        return optionRepository.findByQuestion_IdIn(List.of(question.getId())).stream()
                .sorted(Comparator.comparing(QuestionOption::getId)).toList();
    }

    Question written(String reference, int points, GradingStrategy strategy) {
        Question question = newWritten(category);
        question.getWrittenAnswerConfig().setReferenceAnswer(reference);
        question.getWrittenAnswerConfig().setMaxScore(BigDecimal.valueOf(points));
        question.getWrittenAnswerConfig().setGradingStrategy(strategy);
        return questionRepository.save(question);
    }
}
