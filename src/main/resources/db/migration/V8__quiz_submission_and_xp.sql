-- V8: a quiz can be submitted. Stores the answers, their correction and the XP they earn.

ALTER TABLE quiz_session
    ADD COLUMN submitted_at       DATETIME(6) NULL,
    ADD COLUMN client_app_version VARCHAR(30) NULL,
    ADD COLUMN client_platform    VARCHAR(20) NULL,
    ADD COLUMN went_offline       BIT NOT NULL DEFAULT 0;

-- "correct" and "score" stay NULL until the answer is corrected
ALTER TABLE quiz_session_answers
    ADD COLUMN answer_text        TEXT NULL,
    ADD COLUMN time_spent_seconds INT NULL,
    ADD COLUMN correct            BIT NULL,
    ADD COLUMN score              DECIMAL(38, 2) NULL,
    ADD COLUMN max_score          DECIMAL(38, 2) NULL;

CREATE TABLE quiz_session_answer_options (
    answer_id BIGINT NOT NULL,
    option_id BIGINT NOT NULL,
    PRIMARY KEY (answer_id, option_id),
    CONSTRAINT fk_quiz_answer_option_answer FOREIGN KEY (answer_id) REFERENCES quiz_session_answers (id),
    CONSTRAINT fk_quiz_answer_option_option FOREIGN KEY (option_id) REFERENCES question_option (id)
) ENGINE = InnoDB;

-- One row per gain. The unique key makes it impossible to earn XP twice from the same source.
CREATE TABLE xp_events (
    id          BIGINT       NOT NULL,
    student_id  BIGINT       NOT NULL,
    amount      INT          NOT NULL,
    source      ENUM ('QUIZ_SESSION') NOT NULL,
    source_uuid VARCHAR(255) NOT NULL,
    earned_at   DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_xp_event_source  UNIQUE (student_id, source, source_uuid),
    CONSTRAINT fk_xp_event_student FOREIGN KEY (student_id) REFERENCES students (id),
    INDEX idx_xp_event_student_date (student_id, earned_at)
) ENGINE = InnoDB;

CREATE TABLE xp_events_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO xp_events_seq (next_val) VALUES (1);
