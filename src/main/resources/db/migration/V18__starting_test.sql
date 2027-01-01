-- V18: the starting test, taken once by each student.

ALTER TABLE quiz_session
    MODIFY COLUMN session_type ENUM ('DAILY','DIAGNOSTIC','LESSON','TRAINING','WEEKLY') NOT NULL;
