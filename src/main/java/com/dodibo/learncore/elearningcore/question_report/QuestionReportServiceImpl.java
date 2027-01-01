package com.dodibo.learncore.elearningcore.question_report;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository;
import com.dodibo.learncore.elearningcore.question.Question;
import com.dodibo.learncore.elearningcore.question.QuestionRepository;
import com.dodibo.learncore.elearningcore.question_report.QuestionReportRepository.QuestionTotal;
import com.dodibo.learncore.elearningcore.question_report.QuestionReportRepository.ReportRow;
import com.dodibo.learncore.elearningcore.question_report.dto.CloseReportsRequest;
import com.dodibo.learncore.elearningcore.question_report.dto.FindReportsQuery;
import com.dodibo.learncore.elearningcore.question_report.dto.ReportQuestionRequest;
import com.dodibo.learncore.elearningcore.question_report.dto.ReportedQuestionResponse;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportReason;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportStatus;
import com.dodibo.learncore.elearningcore.session.QuizSessionAnswerRepository;
import com.dodibo.learncore.elearningcore.weekly_quiz.WeeklyQuiz;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.student.StudentRepository;
import com.dodibo.learncore.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestionReportServiceImpl implements QuestionReportService {

    private final QuestionReportRepository questionReportRepository;
    private final QuestionRepository questionRepository;
    private final QuizSessionAnswerRepository quizSessionAnswerRepository;
    private final UserQuestionStatisticsRepository statisticsRepository;
    private final StudentRepository studentRepository;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    @Transactional
    public void report(ReportQuestionRequest request) {
        User user = tenantMemberResolver.requireCurrentUser();
        // First query on purpose: a second tap waits here, then finds the report the first one created
        studentRepository.lockRow(user.getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students can report a question"));
        Question question = requireQuestion(request.questionUuid());
        if (!quizSessionAnswerRepository.wasShownWithAnswer(user.getId(), question.getId(),
                WeeklyQuiz.oldestSecretWeekStart(LocalDate.now(clock)))) {
            throw new ResourceNotFoundException("Question not found in your quizzes: " + request.questionUuid());
        }
        if (request.reason() == ReportReason.UNFAIR_GRADE && question.getWrittenAnswerConfig() == null) {
            throw new OperationNotPermittedException("UNFAIR_GRADE is only for written answers");
        }

        QuestionReport report = questionReportRepository
                .findByStudent_IdAndQuestion_IdAndStatus(user.getId(), question.getId(), ReportStatus.OPEN)
                .orElseGet(() -> QuestionReport.builder()
                        .student(studentRepository.getReferenceById(user.getId())).question(question).build());
        report.setReason(request.reason());
        report.setComment(request.comment() == null || request.comment().isBlank() ? null : request.comment().strip());
        report.setReportedAt(LocalDateTime.now(clock));
        questionReportRepository.save(report);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReportedQuestionResponse> getReportedQuestions(FindReportsQuery query) {
        Long tenantId = tenantMemberResolver.requireCallerTenant().getId();
        Page<QuestionTotal> totals =
                questionReportRepository.findReportedQuestions(tenantId, query.getStatus(), query.toPageable());
        List<Long> ids = totals.map(QuestionTotal::questionId).getContent();

        // One query for each kind of data, whatever the number of questions
        Map<Long, Question> questions = questionRepository.findWithCategoryByIdIn(ids).stream()
                .collect(Collectors.toMap(Question::getId, Function.identity()));
        Map<Long, List<ReportRow>> reports = questionReportRepository.findReports(ids, query.getStatus()).stream()
                .collect(Collectors.groupingBy(ReportRow::questionId));
        Map<Long, UserQuestionStatisticsRepository.QuestionSuccess> successes =
                statisticsRepository.countSuccesses(ids).stream().collect(Collectors.toMap(
                        UserQuestionStatisticsRepository.QuestionSuccess::questionId, Function.identity()));

        return totals.map(total -> toResponse(total, questions.get(total.questionId()),
                reports.getOrDefault(total.questionId(), List.of()), successes.get(total.questionId())));
    }

    @Override
    @Transactional
    public void closeReports(String questionUuid, CloseReportsRequest request) {
        if (request.status() == ReportStatus.OPEN) {
            throw new OperationNotPermittedException("status must be RESOLVED or REJECTED");
        }
        Question question = requireQuestion(questionUuid);
        questionReportRepository.closeOpenReports(question.getId(), request.status(), LocalDateTime.now(clock));
    }

    private Question requireQuestion(String uuid) {
        Long tenantId = tenantMemberResolver.requireCallerTenant().getId();
        return questionRepository.findByUuidAndTenantIdAndIsDeletedFalse(uuid, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Question not found: " + uuid));
    }

    private static ReportedQuestionResponse toResponse(
            QuestionTotal total, Question question, List<ReportRow> reports,
            UserQuestionStatisticsRepository.QuestionSuccess success) {
        return new ReportedQuestionResponse(
                question.getUuid(),
                question.getQuestionText(),
                question.getCategory().getUuid(),
                question.getCategory().getName().strip(),
                total.reportCount(),
                mainReason(reports),
                total.lastReportedAt(),
                success == null ? 0 : success.answered(),
                success == null ? 0 : success.correct(),
                reports.stream().map(r -> new ReportedQuestionResponse.Report(
                        r.username(), r.reason(), r.comment(), r.reportedAt())).toList());
    }

    /** @param reports the latest first */
    private static ReportReason mainReason(List<ReportRow> reports) {
        Map<ReportReason, Integer> counts = new EnumMap<>(ReportReason.class);
        reports.forEach(report -> counts.merge(report.reason(), 1, Integer::sum));
        ReportReason main = null;
        for (ReportRow report : reports) {
            if (main == null || counts.get(report.reason()) > counts.get(main)) {
                main = report.reason();
            }
        }
        return main;
    }
}
