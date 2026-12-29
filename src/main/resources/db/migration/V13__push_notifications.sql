-- V13: the phones that receive notifications, and what was already sent to each student.

-- Tokens are case-sensitive, and MySQL compares text without case by default: hence ascii_bin
CREATE TABLE student_devices (
    id            BIGINT       NOT NULL,
    student_id    BIGINT       NOT NULL,
    token         VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    platform      ENUM ('ANDROID','IOS') NOT NULL,
    registered_at DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_device_token   UNIQUE (token),
    CONSTRAINT fk_student_device_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE = InnoDB;

CREATE TABLE student_devices_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO student_devices_seq (next_val) VALUES (1);

-- The unique key makes it impossible to notify a student twice about the same thing
CREATE TABLE sent_notifications (
    id                BIGINT       NOT NULL,
    student_id        BIGINT       NOT NULL,
    notification_type ENUM ('DAILY_QUIZ_REMINDER','RESULTS_AVAILABLE','WEEKLY_QUIZ_OPENING') NOT NULL,
    target_uuid       VARCHAR(255) NOT NULL,
    sent_at           DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_sent_notification         UNIQUE (student_id, notification_type, target_uuid),
    CONSTRAINT fk_sent_notification_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE = InnoDB;

CREATE TABLE sent_notifications_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO sent_notifications_seq (next_val) VALUES (1);
