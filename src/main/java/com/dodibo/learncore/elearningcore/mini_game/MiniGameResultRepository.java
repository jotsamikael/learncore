package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameTotals;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MiniGameResultRepository extends JpaRepository<MiniGameResult, Long> {

    /** At most one: see the unique key uk_mini_game_result_client. */
    Optional<MiniGameResult> findByStudent_IdAndClientResultId(Long studentId, String clientResultId);

    /** The best score without counting this result, 0 if it is the only one. */
    @Query("""
            SELECT COALESCE(MAX(r.score), 0) FROM MiniGameResult r
            WHERE r.student.id = :studentId AND r.miniGame.id = :gameId AND r.id <> :resultId
            """)
    int findBestOtherScore(
            @Param("studentId") Long studentId, @Param("gameId") Long gameId, @Param("resultId") Long resultId);

    /** One row per game played. Games never played are missing. */
    @Query("""
            SELECT new com.dodibo.learncore.elearningcore.mini_game.dto.MiniGameTotals(
                r.miniGame.id, COUNT(r), MAX(r.score), SUM(r.correctAnswers), SUM(r.totalQuestions), SUM(r.durationSeconds))
            FROM MiniGameResult r
            WHERE r.student.id = :studentId
            GROUP BY r.miniGame.id
            """)
    List<MiniGameTotals> findTotalsByGame(@Param("studentId") Long studentId);

    /** Includes the games withdrawn since. */
    @Query("SELECT COALESCE(SUM(r.durationSeconds), 0) FROM MiniGameResult r WHERE r.student.id = :studentId")
    long sumDurationSeconds(@Param("studentId") Long studentId);
}
