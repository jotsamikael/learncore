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

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentProfileServiceImpl implements StudentProfileService {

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
        List<CategoryMastery> mastery = userQuestionStatisticsRepository.findMasteryBySubject(student.getId()).stream()
                .sorted(CategoryMastery.BEST_FIRST).toList();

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
                        .filter(CategoryMastery::reliable)
                        .findFirst().map(Mastery::of).orElse(null),
                mastery.stream().map(Mastery::of).toList(),
                student.getSubscriptionType(),
                NotificationChoices.of(student));
    }
}
