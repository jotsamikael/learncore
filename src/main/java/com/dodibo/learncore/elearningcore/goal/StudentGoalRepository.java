package com.dodibo.learncore.elearningcore.goal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StudentGoalRepository extends JpaRepository<StudentGoal, Long> {

    Optional<StudentGoal> findByStudent_Id(Long studentId);
}
