package com.dodibo.learncore.student;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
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

    /** Locks the student's row until the end of the transaction: their other requests using it wait. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Student s WHERE s.id = :id")
    Optional<Student> findByIdForUpdate(@Param("id") Long id);
}
