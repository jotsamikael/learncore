package com.dodibo.learncore.elearningcore.profile;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository;
import com.dodibo.learncore.elearningcore.home.StreakCalculator;
import com.dodibo.learncore.elearningcore.mini_game.MiniGameResultRepository;
import com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery;
import com.dodibo.learncore.elearningcore.profile.dto.StudentProfileResponse;
import com.dodibo.learncore.elearningcore.profile.dto.StudentProfileResponse.Mastery;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import com.dodibo.learncore.student.dto.NotificationChoices;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentProfileServiceImpl implements StudentProfileService {

    /** With fewer answers, one lucky question (100 %) would make any subject the best one. */
    private static final int MIN_QUESTIONS_FOR_BEST = 5;

    private static final Comparator<Mastery> BEST_FIRST = Comparator.comparing(Mastery::percentage).reversed()
            .thenComparing(Comparator.comparing(Mastery::answeredQuestions).reversed())
            .thenComparing(Mastery::categoryName, String.CASE_INSENSITIVE_ORDER);

    private final StudentRepository studentRepository;
    private final QuizSessionRepository quizSessionRepository;
    private final MiniGameResultRepository miniGameResultRepository;
    private final UserQuestionStatisticsRepository userQuestionStatisticsRepository;
    private final StreakCalculator streakCalculator;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    public StudentProfileResponse getProfile() {
        Student student = studentRepository.findById(tenantMemberResolver.requireCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students have a profile"));
        LocalDate today = LocalDate.now(clock);
        List<Mastery> mastery = findMastery(student.getId());

        return new StudentProfileResponse(
                student.getUsername(),
                student.getAvatarUrl(),
                student.getXp(),
                student.getLevel(),
                student.xpToNextLevel(),
                streakCalculator.calculate(student.getId(), today).days(),
                quizSessionRepository.countFinishedSince(student.getId(), today.atStartOfDay()),
                quizSessionRepository.sumDurationSeconds(student.getId())
                        + miniGameResultRepository.sumDurationSeconds(student.getId()),
                mastery.stream()
                        .filter(category -> category.answeredQuestions() >= MIN_QUESTIONS_FOR_BEST)
                        .findFirst().orElse(null),
                mastery,
                student.getSubscriptionType(),
                NotificationChoices.of(student));
    }

    private List<Mastery> findMastery(Long studentId) {
        return userQuestionStatisticsRepository.findMasteryByCategory(studentId).stream()
                .map(StudentProfileServiceImpl::toMastery)
                .sorted(BEST_FIRST)
                .toList();
    }

    private static Mastery toMastery(CategoryMastery category) {
        return new Mastery(
                category.categoryUuid(),
                category.categoryName().strip(),
                BigDecimal.valueOf(category.mastered() * 100)
                        .divide(BigDecimal.valueOf(category.answered()), 2, RoundingMode.HALF_UP),
                category.answered());
    }
}
