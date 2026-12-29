package com.dodibo.learncore.elearningcore.weekly_quiz;

import com.dodibo.learncore.elearningcore.weekly_quiz.dto.CurrentExamResponse;
import com.dodibo.learncore.student.Student;

import java.util.Optional;

public interface CurrentExamService {

    CurrentExamResponse getCurrentExam();

    /** Empty when no exam is open, or when it has no usable question: starting it would fail. */
    Optional<CurrentExamResponse> findCurrentExam(Student student);
}
