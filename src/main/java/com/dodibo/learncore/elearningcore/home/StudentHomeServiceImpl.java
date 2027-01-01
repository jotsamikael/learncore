package com.dodibo.learncore.elearningcore.home;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuiz;
import com.dodibo.learncore.elearningcore.daily_quiz.DailyQuizRepository;
import com.dodibo.learncore.elearningcore.goal.OfficialScoreRepository;
import com.dodibo.learncore.elearningcore.goal.StudentGoal;
import com.dodibo.learncore.elearningcore.goal.StudentGoalRepository;
import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse;
import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse.DailyQuizCard;
import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse.Goal;
import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse.LastActivity;
import com.dodibo.learncore.elearningcore.home.dto.StudentHomeResponse.WeeklyQuizCard;
import com.dodibo.learncore.elearningcore.lesson.NextLessonFinder;
import com.dodibo.learncore.elearningcore.programme.DailyProgrammeService;
import com.dodibo.learncore.elearningcore.session.QuizQuestionRepository;
import com.dodibo.learncore.elearningcore.session.QuizSession;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.SessionType;
import com.dodibo.learncore.elearningcore.weekly_quiz.CurrentExamService;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.elearningcore.weekly_quiz.dto.ExamStatus;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class StudentHomeServiceImpl implements StudentHomeService {

    private static final DailyQuizCard NO_DAILY_QUIZ = new DailyQuizCard(false, 0, false, null);
    private static final WeeklyQuizCard NO_EXAM = new WeeklyQuizCard(false, null, null, null);

    private final StudentRepository studentRepository;
    private final DailyQuizRepository dailyQuizRepository;
    private final CurrentExamService currentExamService;
    private final QuizSessionRepository quizSessionRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final StreakCalculator streakCalculator;
    private final NextLessonFinder nextLessonFinder;
    private final DailyProgrammeService dailyProgrammeService;
    private final StudentGoalRepository studentGoalRepository;
    private final OfficialScoreRepository officialScoreRepository;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    // Not read-only: the first call of the day creates the programme. READ_COMMITTED: see DailyProgrammeService
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentHomeResponse getHome() {
        Student student = studentRepository.findById(tenantMemberResolver.requireCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students have a home screen"));
        LocalDate today = LocalDate.now(clock);
        Optional<StudentGoal> goal = studentGoalRepository.findByStudent_Id(student.getId());
        LastActivity lastActivity = quizSessionRepository
                .findLastActivities(student.getId(), Limit.of(1)).stream().findFirst().orElse(null);

        LocalDate examDate = goal.map(StudentGoal::getExamDate).orElse(null);

        return new StudentHomeResponse(
                student.getUsername(),
                student.getXp(),
                student.getLevel(),
                streakCalculator.calculate(student.getId(), today),
                dailyQuiz(student, today),
                nextLessonFinder.find(student).orElse(null),
                weeklyQuiz(student),
                lastActivity,
                goal.map(saved -> new Goal(examDate, saved.daysLeft(today))).orElse(null),
                officialScoreDue(student, examDate, today),
                diagnosticStatus(student, today),
                dailyProgrammeService.summarizeToday(student));
    }

    private ExamStatus diagnosticStatus(Student student, LocalDate today) {
        Optional<QuizSession> session = quizSessionRepository
                .findFirstByUser_IdAndSessionTypeAndIsDeletedFalse(student.getId(), SessionType.DIAGNOSTIC);
        if (session.isPresent()) {
            return ExamStatus.valueOf(session.get().getStatus().name());
        }
        // Without any question, starting the test would fail, so it is not offered
        long questions = quizQuestionRepository.countDiagnosticQuestions(
                student.getTenantId(), WeeklyQuiz.oldestSecretWeekStart(today));
        return questions == 0 ? null : ExamStatus.NOT_STARTED;
    }

    /** Any score saved since the exam counts, because the student may have taken it on another date. */
    private boolean officialScoreDue(Student student, LocalDate examDate, LocalDate today) {
        return examDate != null && examDate.isBefore(today) && !officialScoreRepository
                .existsByStudent_IdAndSavedAtGreaterThanEqual(student.getId(), examDate.atStartOfDay());
    }

    private DailyQuizCard dailyQuiz(Student student, LocalDate today) {
        Optional<DailyQuiz> quiz = dailyQuizRepository.findByTenant_IdAndQuizDate(student.getTenantId(), today)
                .filter(daily -> !daily.isDeleted());
        if (quiz.isEmpty()) {
            return NO_DAILY_QUIZ;
        }
        Optional<QuizSession> session =
                quizSessionRepository.findByUser_IdAndDailyQuiz_Id(student.getId(), quiz.get().getId());
        if (session.isPresent()) {
            return new DailyQuizCard(true, session.get().getTotalQuestions(),
                    session.get().getStatus() != SessionStatus.IN_PROGRESS, session.get().getUuid());
        }
        // Without a usable question, starting the quiz would fail, so it is not offered
        long questions = quizQuestionRepository.countUsableDailyQuestions(quiz.get().getId());
        return questions == 0 ? NO_DAILY_QUIZ : new DailyQuizCard(true, questions, false, null);
    }

    private WeeklyQuizCard weeklyQuiz(Student student) {
        return currentExamService.findCurrentExam(student)
                .map(exam -> new WeeklyQuizCard(true, exam.closesAt(), exam.myStatus(), exam.sessionUuid()))
                .orElse(NO_EXAM);
    }
}
