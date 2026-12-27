package com.dodibo.learncore.elearningcore.xp;

import com.dodibo.learncore.student.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class XpService {

    private final XpEventRepository xpEventRepository;
    private final Clock clock;

    /**
     * Records the gain and updates the student's total together.
     * MANDATORY: the caller's transaction must also hold the lock on the student (findByIdForUpdate).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void award(Student student, int amount, XpSource source, String sourceUuid) {
        if (amount <= 0) {
            return;
        }
        xpEventRepository.save(XpEvent.builder()
                .student(student)
                .amount(amount)
                .source(source)
                .sourceUuid(sourceUuid)
                .earnedAt(LocalDateTime.now(clock))
                .build());
        student.addXp(amount);
    }
}
