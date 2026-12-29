package com.dodibo.learncore.elearningcore.weekly_quiz;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.session.QuizQuestionRepository;
import com.dodibo.learncore.elearningcore.session.QuizSession;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.dto.CurrentExamResponse;
import com.dodibo.learncore.elearningcore.weekly_quiz.dto.ExamStatus;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrentExamServiceImpl implements CurrentExamService {

    private final WeeklyQuizRepository weeklyQuizRepository;
    private final QuizSessionRepository quizSessionRepository;
    private final QuizQuestionRepository quizQuestionRepository;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    public CurrentExamResponse getCurrentExam() {
        if (!(tenantMemberResolver.requireCurrentUser() instanceof Student student)) {
            throw new OperationNotPermittedException("Only students can take the exam");
        }
        return findCurrentExam(student)
                .orElseThrow(() -> new ResourceNotFoundException("There is no exam this week"));
    }

    @Override
    public Optional<CurrentExamResponse> findCurrentExam(Student student) {
        LocalDate today = LocalDate.now(clock);
        return weeklyQuizRepository
                .findFirstByTenant_IdAndIsDeletedFalseAndWeekStartBetweenOrderByWeekStartDesc(
                        student.getTenantId(), WeeklyQuiz.oldestOpenWeekStart(today), today)
                .map(exam -> toResponse(exam, quizSessionRepository
                        .findByUser_IdAndWeeklyQuiz_Id(student.getId(), exam.getId()).orElse(null)))
                .filter(exam -> exam.questionCount() > 0);
    }

    /** @param session null if the student has not started; otherwise its question count is the one they got */
    private CurrentExamResponse toResponse(WeeklyQuiz exam, QuizSession session) {
        return new CurrentExamResponse(
                exam.getUuid(),
                exam.getWeekStart(),
                exam.closesAt(),
                exam.submissionDeadline(),
                exam.getDurationMinutes(),
                session == null
                        ? quizQuestionRepository.countUsableWeeklyQuestions(exam.getId())
                        : session.getTotalQuestions(),
                session == null ? ExamStatus.NOT_STARTED : ExamStatus.valueOf(session.getStatus().name()),
                session == null ? null : session.getStartedAt(),
                session == null ? null : session.getUuid());
    }
}
