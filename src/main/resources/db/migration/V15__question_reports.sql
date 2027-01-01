-- V15: the problems students report about a question.

CREATE TABLE question_reports (
    id             BIGINT       NOT NULL,
    student_id     BIGINT       NOT NULL,
    question_id    BIGINT       NOT NULL,
    reason         ENUM ('OTHER','UNCLEAR','UNFAIR_GRADE','UNREADABLE','WRONG_ANSWER') NOT NULL,
    report_comment VARCHAR(500) NULL,
    status         ENUM ('OPEN','REJECTED','RESOLVED') NOT NULL,
    reported_at    DATETIME(6)  NOT NULL,
    closed_at      DATETIME(6)  NULL,
    PRIMARY KEY (id),
    INDEX idx_question_report_status (status, question_id),
    CONSTRAINT fk_question_report_student  FOREIGN KEY (student_id)  REFERENCES students (id),
    CONSTRAINT fk_question_report_question FOREIGN KEY (question_id) REFERENCES question (id)
) ENGINE = InnoDB;

CREATE TABLE question_reports_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO question_reports_seq (next_val) VALUES (1);
