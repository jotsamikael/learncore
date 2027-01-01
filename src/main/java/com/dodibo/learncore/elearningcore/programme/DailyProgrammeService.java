package com.dodibo.learncore.elearningcore.programme;

import com.dodibo.learncore.elearningcore.programme.dto.DailyProgrammeResponse;
import com.dodibo.learncore.elearningcore.programme.dto.ProgrammeSummary;
import com.dodibo.learncore.student.Student;

public interface DailyProgrammeService {

    /** Today's programme of the current student. The first call of the day creates it. */
    DailyProgrammeResponse getToday();

    /** Same, inside the caller's transaction, which must be READ_COMMITTED. */
    ProgrammeSummary summarizeToday(Student student);

    /**
     * Lets the next call create today's programme again, for example with a new daily time. Does nothing once
     * a step is started. The caller must hold the lock on the student (findByIdForUpdate).
     */
    void renewIfNotStarted(Student student);
}
