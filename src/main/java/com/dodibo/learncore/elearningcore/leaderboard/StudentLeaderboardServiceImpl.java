package com.dodibo.learncore.elearningcore.leaderboard;

import com.dodibo.learncore.common.tenant.TenantMemberResolver;
import com.dodibo.learncore.elearningcore.leaderboard.dto.RankedStudent;
import com.dodibo.learncore.elearningcore.leaderboard.dto.StudentLeaderboardResponse;
import com.dodibo.learncore.elearningcore.leaderboard.dto.StudentLeaderboardResponse.Entry;
import com.dodibo.learncore.elearningcore.leaderboard.dto.StudentLeaderboardResponse.Me;
import com.dodibo.learncore.elearningcore.leaderboard.dto.StudentsAhead;
import com.dodibo.learncore.elearningcore.leaderboard.enums.LeaderboardPeriod;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Calculated from the XP history at each request, so it is always up to date and nothing has to be reset.
 * Students with the same XP share the same rank: 1, 2, 2, 4.
 */
@Service
@RequiredArgsConstructor
public class StudentLeaderboardServiceImpl implements StudentLeaderboardService {

    private static final Limit TOP_SIZE = Limit.of(50);

    private final StudentLeaderboardRepository studentLeaderboardRepository;
    private final TenantMemberResolver tenantMemberResolver;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public StudentLeaderboardResponse getLeaderboard(LeaderboardPeriod period) {
        if (!(tenantMemberResolver.requireCurrentUser() instanceof Student student)) {
            throw new OperationNotPermittedException("Only students have a leaderboard");
        }
        LocalDateTime from = period.firstDay(LocalDate.now(clock)).atStartOfDay();
        List<RankedStudent> top = studentLeaderboardRepository.findTop(student.getTenantId(), from, TOP_SIZE);
        return new StudentLeaderboardResponse(period, toEntries(top, student.getId()), findMe(student, from));
    }

    private static List<Entry> toEntries(List<RankedStudent> top, Long studentId) {
        List<Entry> entries = new ArrayList<>();
        for (RankedStudent ranked : top) {
            Entry previous = entries.isEmpty() ? null : entries.getLast();
            long rank = previous != null && previous.xp() == ranked.xp() ? previous.rank() : entries.size() + 1;
            entries.add(new Entry(rank, ranked.username(), ranked.avatarUrl(), ranked.xp(),
                    ranked.studentId().equals(studentId)));
        }
        return entries;
    }

    /** Searched separately, because the student is often outside the top. */
    private Me findMe(Student student, LocalDateTime from) {
        long xp = studentLeaderboardRepository.sumXp(student.getId(), from);
        if (xp == 0) {
            return new Me(null, student.getUsername(), student.getAvatarUrl(), 0, null);
        }
        StudentsAhead ahead = studentLeaderboardRepository.findStudentsAhead(student.getTenantId(), from, xp);
        return new Me(ahead.count() + 1, student.getUsername(), student.getAvatarUrl(), xp,
                ahead.closestXp() == null ? null : ahead.closestXp() - xp);
    }
}
