package com.dodibo.learncore.elearningcore.goal;

import com.dodibo.learncore.elearningcore.goal.dto.GoalRequest;
import com.dodibo.learncore.elearningcore.goal.dto.GoalResponse;
import com.dodibo.learncore.elearningcore.goal.dto.OfficialScoreRequest;
import com.dodibo.learncore.elearningcore.programme.DailyProgrammeService;
import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.exception.ResourceNotFoundException;
import com.dodibo.learncore.security.SecurityUtils;
import com.dodibo.learncore.student.Student;
import com.dodibo.learncore.student.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StudentGoalServiceImpl implements StudentGoalService {

    private static final Set<Integer> DAILY_MINUTES = Set.of(15, 30, 45, 60);

    private final StudentGoalRepository studentGoalRepository;
    private final OfficialScoreRepository officialScoreRepository;
    private final StudentRepository studentRepository;
    private final DailyProgrammeService dailyProgrammeService;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public GoalResponse getGoal() {
        return studentGoalRepository.findByStudent_Id(SecurityUtils.getCurrentUser().getId())
                .map(GoalResponse::of)
                .orElseThrow(() -> new ResourceNotFoundException("No goal yet"));
    }

    @Override
    @Transactional
    public GoalResponse saveGoal(GoalRequest request) {
        if (!DAILY_MINUTES.contains(request.dailyMinutes())) {
            throw new OperationNotPermittedException("dailyMinutes must be 15, 30, 45 or 60");
        }
        Student student = lockCurrentStudent();
        StudentGoal goal = studentGoalRepository.findByStudent_Id(student.getId())
                .orElseGet(() -> StudentGoal.builder().student(student).build());
        // The saved date is accepted even once it has passed, so that the rest of the goal can still be edited
        if (request.examDate() != null && request.examDate().isBefore(LocalDate.now(clock))
                && !request.examDate().equals(goal.getExamDate())) {
            throw new OperationNotPermittedException("examDate cannot be in the past");
        }
        if (goal.getDailyMinutes() != request.dailyMinutes()) {
            dailyProgrammeService.renewIfNotStarted(student);
        }
        goal.setExamDate(request.examDate());
        goal.setTargetScore(request.targetScore());
        goal.setDailyMinutes(request.dailyMinutes());
        goal.setPreviousScore(request.previousScore());
        return GoalResponse.of(studentGoalRepository.save(goal));
    }

    @Override
    @Transactional
    public void saveOfficialScore(OfficialScoreRequest request) {
        if (request.examDate().isAfter(LocalDate.now(clock))) {
            throw new OperationNotPermittedException("examDate cannot be in the future");
        }
        Student student = lockCurrentStudent();
        OfficialScore score = officialScoreRepository
                .findByStudent_IdAndExamDate(student.getId(), request.examDate())
                .orElseGet(() -> OfficialScore.builder().student(student).examDate(request.examDate()).build());
        score.setScore(request.score());
        score.setSavedAt(LocalDateTime.now(clock));
        officialScoreRepository.save(score);
    }

    /** First query on purpose: a second tap waits here, then finds the row the first one created. */
    private Student lockCurrentStudent() {
        return studentRepository.findByIdForUpdate(SecurityUtils.getCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students have a goal"));
    }
}
