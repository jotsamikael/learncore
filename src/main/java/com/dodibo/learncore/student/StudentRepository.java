package com.dodibo.learncore.student;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StudentRepository extends JpaRepository<Student, Long>, JpaSpecificationExecutor<Student> {

    Optional<Student> findByEmailAndTenant_Id(String email, Long tenantId);

    Optional<Student> findByUuid(String uuid);

    boolean existsByUsernameAndTenant_Id(String username, Long tenantId);

    boolean existsByUsernameAndTenant_IdAndIdNot(String username, Long tenantId, Long id);

    boolean existsByIdAndTenant_ActiveFalse(Long id);

    /**
     * Locks the student's row until the end of the transaction: their other requests using it wait.
     * The row is locked before the student is read. In a single query, Hibernate may read first and lock
     * second, and a request that waited would then work with outdated XP.
     */
    default Optional<Student> findByIdForUpdate(Long id) {
        return lockRow(id).flatMap(this::findById);
    }

    @Query(value = "SELECT id FROM students WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Long> lockRow(@Param("id") Long id);
}
