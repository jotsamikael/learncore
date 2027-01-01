package com.dodibo.learncore.elearningcore.question_report;

import com.dodibo.learncore.elearningcore.question_report.enums.ReportReason;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface QuestionReportRepository extends JpaRepository<QuestionReport, Long> {

    record QuestionTotal(Long questionId, long reportCount, LocalDateTime lastReportedAt) {
    }

    record ReportRow(Long questionId, String username, ReportReason reason, String comment, LocalDateTime reportedAt) {
    }

    Optional<QuestionReport> findByStudent_IdAndQuestion_IdAndStatus(
            Long studentId, Long questionId, ReportStatus status);

    /** The questions having reports in this status, the most reported first. Deleted questions are left out. */
    @Query(value = """
            SELECT new com.dodibo.learncore.elearningcore.question_report.QuestionReportRepository$QuestionTotal(
                q.id, COUNT(r), MAX(r.reportedAt))
            FROM QuestionReport r JOIN r.question q
            WHERE q.tenant.id = :tenantId AND q.isDeleted = false AND r.status = :status
            GROUP BY q.id
            ORDER BY COUNT(r) DESC, MAX(r.reportedAt) DESC, q.id
            """, countQuery = """
            SELECT COUNT(DISTINCT q.id) FROM QuestionReport r JOIN r.question q
            WHERE q.tenant.id = :tenantId AND q.isDeleted = false AND r.status = :status
            """)
    Page<QuestionTotal> findReportedQuestions(
            @Param("tenantId") Long tenantId, @Param("status") ReportStatus status, Pageable pageable);

    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.question_report.QuestionReportRepository$ReportRow(
                r.question.id, s.username, r.reason, r.comment, r.reportedAt)
            FROM QuestionReport r JOIN r.student s
            WHERE r.question.id IN :questionIds AND r.status = :status
            ORDER BY r.reportedAt DESC, r.id DESC
            """)
    List<ReportRow> findReports(
            @Param("questionIds") Collection<Long> questionIds, @Param("status") ReportStatus status);

    @Modifying
    @Query("""
            UPDATE QuestionReport r SET r.status = :status, r.closedAt = :now
            WHERE r.question.id = :questionId AND r.status = ReportStatus.OPEN
            """)
    void closeOpenReports(@Param("questionId") Long questionId, @Param("status") ReportStatus status,
                          @Param("now") LocalDateTime now);
}
