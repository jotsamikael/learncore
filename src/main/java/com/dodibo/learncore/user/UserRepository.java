package com.dodibo.learncore.user;

import com.dodibo.learncore.staff.Staff;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /** An email can belong to one account per tenant, plus one platform account. */
    List<User> findAllByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCaseAndTenant_Id(String email, Long tenantId);

    Optional<User> findByEmailIgnoreCaseAndTenantIsNull(String email);

    Optional<User> findByUuid(String uuid);

    boolean existsByEmailIgnoreCaseAndTenant_Id(String email, Long tenantId);

    boolean existsByEmailIgnoreCaseAndTenantIsNull(String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.tenant WHERE u.id = :id")
    Optional<User> findByIdWithTenant(@Param("id") Long id);

    @Query("SELECT s FROM Staff s WHERE s.tenant.id = :tenantId")
    List<Staff> findStaffByTenantId(@Param("tenantId") Long tenantId);

    @Query("SELECT s FROM Staff s WHERE s.tenant IS NULL")
    List<Staff> findPlatformStaff();
}
