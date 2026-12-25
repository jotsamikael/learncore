package com.dodibo.learncore.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface TokenRepository extends JpaRepository<Token, Long> {

    Optional<Token> findByToken(String token);

    Optional<Token> findByTokenAndPurpose(String token, TokenPurpose purpose);

    Optional<Token> findFirstByUser_IdAndPurposeOrderByIdTokenDesc(Long userId, TokenPurpose purpose);

    /**
     * Counts one try, unless the limit is already reached. Done in a single UPDATE so that
     * many requests sent at the same moment cannot get past the limit.
     *
     * @return 0 when there is no code, or no try left
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE Token t SET t.attempts = t.attempts + 1
            WHERE t.user.id = :userId AND t.purpose = :purpose AND t.attempts < :maxAttempts""")
    int countAttempt(@Param("userId") Long userId,
                     @Param("purpose") TokenPurpose purpose,
                     @Param("maxAttempts") int maxAttempts);

    @Modifying
    @Transactional
    void deleteByUser_IdAndPurpose(Long userId, TokenPurpose purpose);
}
