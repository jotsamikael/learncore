-- V7: a quiz session now remembers which questions it drew, so that the server can correct it later.

ALTER TABLE quiz_session
    MODIFY COLUMN session_type ENUM ('DAILY','LESSON','TRAINING','WEEKLY') NOT NULL,
    ADD COLUMN status ENUM ('GRADED','GRADING','IN_PROGRESS') NOT NULL DEFAULT 'IN_PROGRESS',
    ADD COLUMN lesson_id BIGINT NULL,
    ADD CONSTRAINT fk_quiz_session_lesson FOREIGN KEY (lesson_id) REFERENCES lesson (id);

-- Older sessions have no questions and could never be finished. Keep the rows, but hide them and free
-- their daily or weekly quiz: otherwise they would be reopened, empty, instead of a real session.
UPDATE quiz_session SET is_deleted = 1, daily_quiz_id = NULL, weekly_quiz_id = NULL;

-- One attempt per student. NULLs never clash in MySQL, so training sessions stay unlimited.
ALTER TABLE quiz_session
    ADD CONSTRAINT uk_quiz_session_user_daily  UNIQUE (user_id, daily_quiz_id),
    ADD CONSTRAINT uk_quiz_session_user_weekly UNIQUE (user_id, weekly_quiz_id);

ALTER TABLE weekly_quiz ADD COLUMN duration_minutes INT NOT NULL DEFAULT 40;

CREATE TABLE quiz_session_answers (
    id              BIGINT NOT NULL,
    quiz_session_id BIGINT NOT NULL,
    question_id     BIGINT NOT NULL,
    position        INT    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_quiz_session_answer_question UNIQUE (quiz_session_id, question_id),
    CONSTRAINT fk_quiz_session_answer_session  FOREIGN KEY (quiz_session_id) REFERENCES quiz_session (id),
    CONSTRAINT fk_quiz_session_answer_question FOREIGN KEY (question_id) REFERENCES question (id)
) ENGINE = InnoDB;

CREATE TABLE quiz_session_answers_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO quiz_session_answers_seq (next_val) VALUES (1);
