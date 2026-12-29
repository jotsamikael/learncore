-- V12: the notifications a student wants. Everyone starts with all of them, and can turn them off in the app.

ALTER TABLE students
    ADD COLUMN daily_quiz_reminder BIT NOT NULL DEFAULT 1,
    ADD COLUMN weekly_quiz_opening BIT NOT NULL DEFAULT 1,
    ADD COLUMN results_available   BIT NOT NULL DEFAULT 1;
