package com.dodibo.learncore.elearningcore.leaderboard;

import com.dodibo.learncore.elearningcore.leaderboard.dto.RankedStudent;
import com.dodibo.learncore.elearningcore.leaderboard.dto.StudentsAhead;
import com.dodibo.learncore.elearningcore.xp.XpEvent;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/** Ranks the students of a tenant by the XP they earned since a date. */
@org.springframework.stereotype.Repository
public interface StudentLeaderboardRepository extends org.springframework.data.repository.Repository<XpEvent, Long> {

    /** Deleted, blocked and never activated accounts are not ranked. */
    String RANKED_EVENTS = """
            FROM XpEvent e JOIN e.student s
            WHERE s.tenant.id = :tenantId AND e.earnedAt >= :from
              AND s.isDeleted = false AND s.accountLocked = false AND s.activated = true
            """;

    /** Best first. Students with the same XP are in alphabetical order. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.leaderboard.dto.RankedStudent(
                s.id, s.username, s.avatarUrl, SUM(e.amount))
            """ + RANKED_EVENTS + """
            GROUP BY s.id, s.username, s.avatarUrl
            ORDER BY SUM(e.amount) DESC, s.username
            """)
    List<RankedStudent> findTop(@Param("tenantId") Long tenantId, @Param("from") LocalDateTime from, Limit limit);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM XpEvent e WHERE e.student.id = :studentId AND e.earnedAt >= :from")
    long sumXp(@Param("studentId") Long studentId, @Param("from") LocalDateTime from);

    /** The inner query totals each student's XP; the outer one counts those above the given amount. */
    @Query("SELECT new com.dodibo.learncore.elearningcore.leaderboard.dto.StudentsAhead(COUNT(t.xp), MIN(t.xp)) "
            + "FROM (SELECT SUM(e.amount) AS xp " + RANKED_EVENTS + " GROUP BY s.id HAVING SUM(e.amount) > :xp) t")
    StudentsAhead findStudentsAhead(
            @Param("tenantId") Long tenantId, @Param("from") LocalDateTime from, @Param("xp") long xp);
}
