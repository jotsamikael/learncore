package com.dodibo.learncore.elearningcore.ai;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.ai.dto.FindQuestionStatisticsQuery;
import com.dodibo.learncore.elearningcore.ai.dto.UserQuestionStatisticsResponse;
import com.dodibo.learncore.elearningcore.session.QuizSessionAnswer;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.tenant.Tenant;
import com.dodibo.learncore.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestionStatisticsServiceImpl implements QuestionStatisticsService {

    private final UserQuestionStatisticsRepository statisticsRepository;
    private final UserQuestionStatisticsMapper statisticsMapper;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public Page<UserQuestionStatisticsResponse> getMyStatistics(FindQuestionStatisticsQuery query) {
        Tenant tenant = tenantMemberResolver.requireCallerTenant();
        User user = tenantMemberResolver.requireCurrentUser();
        Specification<UserQuestionStatistics> spec = UserQuestionStatisticsSpecification.fromQuery(
                query, tenant.getId(), user.getId());
        return statisticsRepository.findAll(spec, query.toPageable())
                .map(statisticsMapper::toResponse);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAnswers(Student student, List<QuizSessionAnswer> answers) {
        List<QuizSessionAnswer> counted = answers.stream()
                .filter(answer -> answer.isGraded() && answer.isAnswered())
                .toList();
        Map<Long, UserQuestionStatistics> byQuestion = statisticsRepository
                .findByUser_IdAndQuestion_IdIn(
                        student.getId(), counted.stream().map(answer -> answer.getQuestion().getId()).toList())
                .stream()
                .collect(Collectors.toMap(statistics -> statistics.getQuestion().getId(), Function.identity()));

        LocalDateTime now = LocalDateTime.now(clock);
        for (QuizSessionAnswer answer : counted) {
            UserQuestionStatistics statistics = byQuestion.computeIfAbsent(
                    answer.getQuestion().getId(), id -> UserQuestionStatistics.builder()
                            .tenant(student.getTenant())
                            .user(student)
                            .question(answer.getQuestion())
                            .build());
            statistics.recordAnswer(answer.getCorrect(), answer.getTimeSpentSeconds(), now);
        }
        statisticsRepository.saveAll(byQuestion.values());
    }
}
