package com.dodibo.learncore.student;

import com.dodibo.learncore.exception.OperationNotPermittedException;
import com.dodibo.learncore.security.SecurityUtils;
import com.dodibo.learncore.student.dto.NotificationChoices;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentNotificationServiceImpl implements StudentNotificationService {

    private final StudentRepository studentRepository;

    @Override
    @Transactional
    public NotificationChoices updateChoices(NotificationChoices choices) {
        // Locked, so that a quiz submitted at the same moment does not make this fail
        Student student = studentRepository.findByIdForUpdate(SecurityUtils.getCurrentUser().getId())
                .orElseThrow(() -> new OperationNotPermittedException("Only students have notification choices"));
        student.setDailyQuizReminder(choices.dailyQuizReminder());
        student.setWeeklyQuizOpening(choices.weeklyQuizOpening());
        student.setResultsAvailable(choices.resultsAvailable());
        return NotificationChoices.of(student);
    }
}
