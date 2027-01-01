package com.dodibo.learncore.elearningcore.programme;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.goal.StudentGoal;
import com.dodibo.learncore.elearningcore.goal.StudentGoalRepository;
import com.dodibo.learncore.elearningcore.lesson.UserLessonProgressRepository;
import com.dodibo.learncore.elearningcore.programme.dto.DailyProgrammeResponse;
import com.dodibo.learncore.elearningcore.programme.dto.ProgrammeSummary;
import com.dodibo.learncore.elearningcore.programme.enums.ProgrammeItemType;
import com.dodibo.learncore.elearningcore.session.QuizQuestionPicker;
import com.dodibo.learncore.elearningcore.session.QuizSession;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import com.dodibo.learncore.elearningcore.session.enums.SessionStatus;
import com.dodibo.learncore.elearningcore.session.enums.TrainingMode;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class DailyProgrammeServiceImpl implements DailyProgrammeService {

    private static final int DEFAULT_DAILY_MINUTES = 30;

    private final DailyProgrammeRepository dailyProgrammeRepository;
    private final ProgrammePlanner programmePlanner;
    private final StudentGoalRepository studentGoalRepository;
    private final UserLessonProgressRepository userLessonProgressRepository;
    private final QuizSessionRepository quizSessionRepository;
    private final QuizQuestionPicker quizQuestionPicker;
    private final StudentRepository studentRepository;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    // READ_COMMITTED: after waiting for the lock, the programme another request created must be visible
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public DailyProgrammeResponse getToday() {
        Student student = studentRepository.findById(tenantMemberResolver.requireCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students have a programme"));
        return today(student);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public ProgrammeSummary summarizeToday(Student student) {
        return ProgrammeSummary.of(today(student));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void renewIfNotStarted(Student student) {
        dailyProgrammeRepository.findByStudent_IdAndDate(student.getId(), LocalDate.now(clock))
                .filter(programme -> programme.getItems().stream()
                        .noneMatch(item -> item.getQuizSession() != null || isDone(item, student)))
                .ifPresent(dailyProgrammeRepository::delete);
    }

    private DailyProgrammeResponse today(Student student) {
        LocalDate today = LocalDate.now(clock);
        Optional<StudentGoal> goal = studentGoalRepository.findByStudent_Id(student.getId());
        List<DailyProgrammeItem> items = dailyProgrammeRepository.findByStudent_IdAndDate(student.getId(), today)
                .or(() -> create(student, goal.map(StudentGoal::getDailyMinutes).orElse(DEFAULT_DAILY_MINUTES), today))
                .map(DailyProgramme::getItems).orElse(List.of());

        List<DailyProgrammeResponse.Item> steps = new ArrayList<>();
        for (DailyProgrammeItem item : items) {
            boolean done = isDone(item, student);
            if (done && item.getType() == ProgrammeItemType.REVIEW && item.getQuizSession() == null) {
                item.setReviewedElsewhere(true); // for the staff's follow-up, which looks at past days
            }
            if (done || canStillBeDone(item, today)) {
                steps.add(toResponse(item, done));
            }
        }
        return new DailyProgrammeResponse(
                today,
                goal.map(saved -> saved.daysLeft(today)).orElse(null),
                goal.map(StudentGoal::getTargetScore).orElse(null),
                steps.stream().filter(step -> !step.done()).mapToInt(DailyProgrammeResponse.Item::minutes).sum(),
                steps);
    }

    /** An empty programme is not saved, so that content added during the day can still fill it. */
    private Optional<DailyProgramme> create(Student student, int dailyMinutes, LocalDate today) {
        studentRepository.lockRow(student.getId()); // a second request waits here, then finds the first one's programme
        Optional<DailyProgramme> existing =
                dailyProgrammeRepository.findByStudent_IdAndDate(student.getId(), today);
        if (existing.isPresent()) {
            return existing;
        }
        List<DailyProgrammeItem> items = programmePlanner.plan(student, dailyMinutes, today);
        if (items.isEmpty()) {
            return Optional.empty();
        }
        DailyProgramme programme = DailyProgramme.builder().student(student).date(today).build();
        for (DailyProgrammeItem item : items) {
            item.setProgramme(programme);
            item.setDisplayOrder(programme.getItems().size() + 1);
            programme.getItems().add(item);
        }
        return Optional.of(dailyProgrammeRepository.save(programme));
    }

    private boolean isDone(DailyProgrammeItem item, Student student) {
        return switch (item.getType()) {
            // The student may also have reviewed everything in a training of their own
            case REVIEW -> isSubmitted(item.getQuizSession()) || item.isReviewedElsewhere()
                    || item.getQuizSession() == null
                    && quizQuestionPicker.countTrainingQuestions(student, null, TrainingMode.REVIEW) == 0;
            case COMPETENCY -> isSubmitted(item.getQuizSession());
            case LESSON -> userLessonProgressRepository
                    .existsByUser_IdAndLesson_Id(student.getId(), item.getLesson().getId());
            case DAILY_QUIZ -> isSubmitted(quizSessionRepository
                    .findByUser_IdAndDailyQuiz_Id(student.getId(), item.getDailyQuiz().getId()).orElse(null));
        };
    }

    private static boolean isSubmitted(QuizSession session) {
        return session != null && session.getStatus() != SessionStatus.IN_PROGRESS;
    }

    /** False once staff have deleted or moved what the step is about. */
    private static boolean canStillBeDone(DailyProgrammeItem item, LocalDate today) {
        return switch (item.getType()) {
            case REVIEW -> true;
            case COMPETENCY -> !item.getCategory().isDeleted();
            case LESSON -> !item.getLesson().isDeleted();
            case DAILY_QUIZ -> !item.getDailyQuiz().isDeleted() && item.getDailyQuiz().getQuizDate().equals(today);
        };
    }

    private static DailyProgrammeResponse.Item toResponse(DailyProgrammeItem item, boolean done) {
        String title = null;
        String targetUuid = null;
        if (item.getCategory() != null) {
            title = item.getCategory().getName().strip();
            targetUuid = item.getCategory().getUuid();
        } else if (item.getLesson() != null) {
            title = item.getLesson().getTitle();
            targetUuid = item.getLesson().getUuid();
        }
        return new DailyProgrammeResponse.Item(item.getUuid(), item.getType(), title, item.getQuestionCount(),
                item.getMinutes(), item.getType().reason(), targetUuid, done);
    }
}
