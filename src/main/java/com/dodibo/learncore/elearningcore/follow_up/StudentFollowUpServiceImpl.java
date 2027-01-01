package com.dodibo.learncore.elearningcore.follow_up;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.ai.UserQuestionStatisticsRepository;
import com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository.FirstProgramme;
import com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository.LastDate;
import com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository.ProgrammesDone;
import com.dodibo.learncore.elearningcore.follow_up.StudentFollowUpRepository.StudentRow;
import com.dodibo.learncore.elearningcore.follow_up.dto.FindFollowUpQuery;
import com.dodibo.learncore.elearningcore.follow_up.dto.FollowUpStatus;
import com.dodibo.learncore.elearningcore.follow_up.dto.StudentFollowUpResponse;
import com.dodibo.learncore.elearningcore.follow_up.dto.StudentFollowUpResponse.Row;
import com.dodibo.learncore.elearningcore.follow_up.dto.StudentProgressResponse;
import com.dodibo.learncore.elearningcore.goal.OfficialScore;
import com.dodibo.learncore.elearningcore.goal.OfficialScoreRepository;
import com.dodibo.learncore.elearningcore.goal.StudentGoal;
import com.dodibo.learncore.elearningcore.goal.StudentGoalRepository;
import com.dodibo.learncore.elearningcore.goal.dto.GoalResponse;
import com.dodibo.learncore.elearningcore.profile.dto.CategoryMastery;
import com.dodibo.learncore.elearningcore.profile.dto.StudentProfileResponse.Mastery;
import com.dodibo.learncore.elearningcore.session.QuizSessionRepository;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentFollowUpServiceImpl implements StudentFollowUpService {

    private static final int WEAKEST_COMPETENCIES = 5;
    private static final int RECENT_QUIZZES = 10;

    /** Inside a status, those not seen for the longest time first. */
    private static final Comparator<Evaluated> MOST_URGENT_FIRST = Comparator.comparing(Evaluated::status)
            .thenComparing(Evaluated::lastSeen)
            .thenComparing(evaluated -> evaluated.student().username(), String.CASE_INSENSITIVE_ORDER)
            .thenComparing(evaluated -> evaluated.student().id());

    private final StudentFollowUpRepository followUpRepository;
    private final OfficialScoreRepository officialScoreRepository;
    private final StudentGoalRepository studentGoalRepository;
    private final UserQuestionStatisticsRepository statisticsRepository;
    private final QuizSessionRepository quizSessionRepository;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    private record Evaluated(
            StudentRow student, FollowUpStatus status, LocalDateTime lastActivity, LocalDateTime lastSeen,
            long programmesDone) {
    }

    @Override
    public StudentFollowUpResponse getFollowUp(FindFollowUpQuery query) {
        LocalDate today = LocalDate.now(clock);
        // Every student is evaluated, because the totals need it. The rows are small and take 5 queries.
        List<Evaluated> all = evaluateAll(tenantMemberResolver.requireCallerTenant().getId(), today);

        Map<FollowUpStatus, Long> summary = new EnumMap<>(FollowUpStatus.class);
        for (FollowUpStatus status : FollowUpStatus.values()) {
            summary.put(status, all.stream().filter(evaluated -> evaluated.status() == status).count());
        }

        Pageable pageable = query.toPageable();
        List<Evaluated> matching = all.stream()
                .filter(evaluated -> query.getStatus() == null || evaluated.status() == query.getStatus())
                .toList();
        List<Evaluated> page = matching.stream().skip(pageable.getOffset()).limit(pageable.getPageSize()).toList();
        Map<Long, Integer> scores = latestScores(page.stream().map(evaluated -> evaluated.student().id()).toList());
        return new StudentFollowUpResponse(summary, new PageImpl<>(
                page.stream().map(evaluated -> toRow(evaluated, scores, today)).toList(), pageable, matching.size()));
    }

    @Override
    public StudentProgressResponse getProgress(String studentUuid) {
        Student student = followUpRepository
                .findByUuidAndTenant_Id(studentUuid, tenantMemberResolver.requireCallerTenant().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found: " + studentUuid));
        Long id = student.getId();
        return new StudentProgressResponse(
                student.getUuid(),
                student.getUsername(),
                student.getEmail(),
                studentGoalRepository.findByStudent_Id(id).map(GoalResponse::of).orElse(null),
                officialScoreRepository.findByStudent_IdInOrderByExamDateDesc(List.of(id)).stream()
                        .map(score -> new StudentProgressResponse.Score(score.getExamDate(), score.getScore()))
                        .toList(),
                statisticsRepository.findMasteryBySubject(id).stream()
                        .sorted(CategoryMastery.BEST_FIRST).map(Mastery::of).toList(),
                statisticsRepository.findMasteryByCompetency(id).stream()
                        .filter(CategoryMastery::reliable)
                        .sorted(CategoryMastery.BEST_FIRST.reversed())
                        .limit(WEAKEST_COMPETENCIES).map(Mastery::of).toList(),
                quizSessionRepository.findLastActivities(id, Limit.of(RECENT_QUIZZES)));
    }

    private List<Evaluated> evaluateAll(Long tenantId, LocalDate today) {
        Map<Long, LocalDateTime> lastActivities = Stream.concat(
                        followUpRepository.findLastQuizzes(tenantId).stream(),
                        followUpRepository.findLastLessons(tenantId).stream())
                .collect(Collectors.toMap(LastDate::studentId, LastDate::at, StudentFollowUpServiceImpl::latest));
        Map<Long, LocalDate> firstProgrammes = followUpRepository.findFirstProgrammes(tenantId).stream()
                .collect(Collectors.toMap(FirstProgramme::studentId, FirstProgramme::date));
        Map<Long, Long> programmesDone = followUpRepository
                .countProgrammesDone(tenantId, FollowUpStatus.firstDay(today)).stream()
                .collect(Collectors.toMap(ProgrammesDone::studentId, ProgrammesDone::count));

        return followUpRepository.findStudents(tenantId).stream()
                .map(student -> {
                    LocalDateTime lastActivity = lastActivities.get(student.id());
                    LocalDateTime lastSeen = lastActivity == null
                            ? student.registeredAt() : latest(lastActivity, student.registeredAt());
                    long done = programmesDone.getOrDefault(student.id(), 0L);
                    FollowUpStatus status = FollowUpStatus.of(lastSeen.toLocalDate(), student.goalId() != null,
                            firstProgrammes.get(student.id()), done, today);
                    return new Evaluated(student, status, lastActivity, lastSeen, done);
                })
                .sorted(MOST_URGENT_FIRST)
                .toList();
    }

    private Map<Long, Integer> latestScores(List<Long> studentIds) {
        return officialScoreRepository.findByStudent_IdInOrderByExamDateDesc(studentIds).stream()
                .collect(Collectors.toMap(
                        score -> score.getStudent().getId(), OfficialScore::getScore, (latest, older) -> latest));
    }

    private static Row toRow(Evaluated evaluated, Map<Long, Integer> scores, LocalDate today) {
        StudentRow student = evaluated.student();
        return new Row(student.uuid(), student.username(), student.email(), evaluated.status(), student.examDate(),
                StudentGoal.daysLeft(student.examDate(), today), evaluated.lastActivity(),
                evaluated.programmesDone(), scores.get(student.id()));
    }

    private static LocalDateTime latest(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }
}
