package com.dodibo.learncore.elearningcore.session;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.bookmark.Bookmark;
import com.dodibo.learncore.elearningcore.bookmark.BookmarkRepository;
import com.dodibo.learncore.elearningcore.category.Category;
import com.dodibo.learncore.elearningcore.category.CategoryRepository;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.lesson.Lesson;
import com.dodibo.learncore.elearningcore.lesson.LessonPathService;
import com.dodibo.learncore.elearningcore.lesson.LessonRepository;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.enums.QuestionType;
import com.dodibo.learncore.elearningcore.question_option.QuestionOption;
import com.dodibo.learncore.elearningcore.question_option.QuestionOptionRepository;
import com.dodibo.learncore.elearningcore.session.dto.FindQuizSessionQuery;
import com.dodibo.learncore.elearningcore.session.dto.QuizSessionResponse;
import com.dodibo.learncore.elearningcore.session.dto.StartQuizSessionRequest;
import com.dodibo.learncore.elearningcore.session.dto.StartedQuizResponse;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuizRepository;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuizSessionServiceImpl implements QuizSessionService {

    private final QuizSessionRepository quizSessionRepository;
    private final QuizSessionAnswerRepository quizSessionAnswerRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final QuizQuestionPicker quizQuestionPicker;
    private final QuestionOptionRepository questionOptionRepository;
    private final BookmarkRepository bookmarkRepository;
    private final CategoryRepository categoryRepository;
    private final DailyQuizRepository dailyQuizRepository;
    private final WeeklyQuizRepository weeklyQuizRepository;
    private final LessonRepository lessonRepository;
    private final LessonPathService lessonPathService;
    private final StudentRepository studentRepository;
    private final QuizSessionMapper quizSessionMapper;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    @Transactional
    public StartedQuizResponse startSession(StartQuizSessionRequest request) {
        // First query on purpose: a second tap waits here, then finds the session the first one created
        Student student = studentRepository.findByIdForUpdate(tenantMemberResolver.requireCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students can take a quiz"));

        return switch (request.sessionType()) {
            case DAILY -> startDaily(student);
            case WEEKLY -> startWeekly(student);
            case LESSON -> startLesson(student, request.lessonUuid());
            case TRAINING -> startTraining(student, request);
        };
    }

    @Override
    @Transactional(readOnly = true)
    public Page<QuizSessionResponse> getSessions(FindQuizSessionQuery query) {
        Tenant tenant = tenantMemberResolver.requireCallerTenant();
        User user = tenantMemberResolver.requireCurrentUser();
        Specification<QuizSession> spec = QuizSessionSpecification.fromQuery(query, tenant.getId(), user.getId());
        return quizSessionRepository.findAll(spec, query.toPageable())
                .map(quizSessionMapper::toResponse);
    }

    private StartedQuizResponse startDaily(Student student) {
        DailyQuiz quiz = dailyQuizRepository.findByTenant_IdAndQuizDate(student.getTenantId(), LocalDate.now(clock))
                .filter(daily -> !daily.isDeleted())
                .orElseThrow(() -> new ResourceNotFoundException("There is no daily quiz today"));

        Optional<QuizSession> existing =
                quizSessionRepository.findByUser_IdAndDailyQuiz_Id(student.getId(), quiz.getId());
        if (existing.isPresent()) {
            return reopen(existing.get());
        }
        return create(newSession(student, SessionType.DAILY).dailyQuiz(quiz).build(),
                quizQuestionRepository.findDailyQuestionIds(quiz.getId()));
    }

    private StartedQuizResponse startWeekly(Student student) {
        LocalDate today = LocalDate.now(clock);
        WeeklyQuiz quiz = weeklyQuizRepository
                .findFirstByTenant_IdAndIsDeletedFalseAndWeekStartBetweenOrderByWeekStartDesc(
                        student.getTenantId(), WeeklyQuiz.oldestOpenWeekStart(today), today)
                .orElseThrow(() -> new ResourceNotFoundException("There is no exam this week"));

        Optional<QuizSession> existing =
                quizSessionRepository.findByUser_IdAndWeeklyQuiz_Id(student.getId(), quiz.getId());
        if (existing.isPresent()) {
            return reopen(existing.get());
        }
        return create(newSession(student, SessionType.WEEKLY).weeklyQuiz(quiz).build(),
                quizQuestionRepository.findWeeklyQuestionIds(quiz.getId()));
    }

    private StartedQuizResponse startLesson(Student student, String lessonUuid) {
        if (!StringUtils.hasText(lessonUuid)) {
            throw new OperationNotPermittedException("lessonUuid is required for a LESSON session");
        }
        lessonPathService.getLessonForStudent(lessonUuid); // refuses a locked lesson
        Lesson lesson = lessonRepository.findByUuidAndTenant_IdAndIsDeletedFalse(lessonUuid, student.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found: " + lessonUuid));

        return create(newSession(student, SessionType.LESSON).lesson(lesson).category(lesson.getCategory()).build(),
                quizQuestionRepository.findLessonQuestionIds(lesson.getId()));
    }

    private StartedQuizResponse startTraining(Student student, StartQuizSessionRequest request) {
        Category category = null;
        if (StringUtils.hasText(request.categoryUuid())) {
            category = categoryRepository
                    .findByUuidAndTenantIdAndIsDeletedFalse(request.categoryUuid(), student.getTenantId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.categoryUuid()));
        }
        return create(newSession(student, SessionType.TRAINING).category(category).build(),
                quizQuestionPicker.drawTrainingQuestions(student, category, request));
    }

    private QuizSession.QuizSessionBuilder newSession(Student student, SessionType type) {
        return QuizSession.builder()
                .tenant(student.getTenant())
                .user(student)
                .sessionType(type)
                .startedAt(LocalDateTime.now(clock));
    }

    private StartedQuizResponse create(QuizSession session, List<Long> questionIds) {
        List<Question> questions = loadInOrder(questionIds);
        Map<Long, List<QuestionOption>> options = loadOptions(questionIds);
        questions = questions.stream()
                .filter(question -> canBeAsked(question, options, session.getSessionType()))
                .toList();
        if (questions.isEmpty()) {
            throw new ResourceNotFoundException("No question is available for this quiz");
        }

        session.setTotalQuestions(questions.size());
        quizSessionRepository.save(session);

        List<QuizSessionAnswer> answers = new ArrayList<>();
        for (Question question : questions) {
            answers.add(QuizSessionAnswer.builder()
                    .quizSession(session)
                    .question(question)
                    .position(answers.size() + 1)
                    .build());
        }
        quizSessionAnswerRepository.saveAll(answers);
        return toResponse(session, questions, options);
    }

    private StartedQuizResponse reopen(QuizSession session) {
        List<Long> questionIds = quizSessionAnswerRepository.findQuestionIds(session.getId());
        return toResponse(session, loadInOrder(questionIds), loadOptions(questionIds));
    }

    private StartedQuizResponse toResponse(
            QuizSession session, List<Question> questions, Map<Long, List<QuestionOption>> options) {
        Map<Long, String> bookmarks = bookmarkRepository
                .findByUser_IdAndQuestion_IdIn(session.getUser().getId(), questions.stream().map(Question::getId).toList())
                .stream()
                .collect(Collectors.toMap(bookmark -> bookmark.getQuestion().getId(), Bookmark::getUuid));
        return quizSessionMapper.toStartedResponse(session, questions, options, bookmarks);
    }

    /** A question deleted or left without a right option after being assigned to a quiz is skipped. */
    private static boolean canBeAsked(Question question, Map<Long, List<QuestionOption>> options, SessionType type) {
        if (question.isDeleted()) {
            return false;
        }
        boolean choice = question.getQuestionType() == QuestionType.MCQ
                || question.getQuestionType() == QuestionType.TRUE_OR_FALSE;
        if (choice) {
            return options.getOrDefault(question.getId(), List.of()).stream().anyMatch(QuestionOption::isCorrect);
        }
        // Outside the exam the phone corrects the answers, and it cannot correct written ones
        return type == SessionType.WEEKLY;
    }

    /** SQL returns rows of an IN (...) in any order, so the wanted order is restored here. */
    private List<Question> loadInOrder(List<Long> questionIds) {
        Map<Long, Question> byId = quizQuestionRepository.findAllForQuiz(questionIds).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        return questionIds.stream().distinct().map(byId::get).filter(Objects::nonNull).toList();
    }

    private Map<Long, List<QuestionOption>> loadOptions(List<Long> questionIds) {
        return questionOptionRepository.findByQuestion_IdInAndIsDeletedFalse(questionIds).stream()
                .sorted(Comparator.comparing(QuestionOption::getId))
                .collect(Collectors.groupingBy(option -> option.getQuestion().getId()));
    }
}
