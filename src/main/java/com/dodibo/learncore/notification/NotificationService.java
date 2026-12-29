package com.dodibo.learncore.notification;

/** Each method can run again at any time: students already notified are left out. */
public interface NotificationService {

    void remindOfDailyQuiz();

    /** On the day the exam opens. */
    void announceExam();

    /** On the day the answers can be reviewed. */
    void announceResults();
}
