-- V17: what each student prepares for, and the scores they got at the real exam.

CREATE TABLE student_goals (
    id             BIGINT NOT NULL,
    student_id     BIGINT NOT NULL,
    exam_date      DATE   NULL,
    target_score   INT    NULL,
    daily_minutes  INT    NOT NULL,
    previous_score INT    NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_goal_student UNIQUE (student_id),
    CONSTRAINT fk_student_goal_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE = InnoDB;

CREATE TABLE student_goals_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO student_goals_seq (next_val) VALUES (1);

CREATE TABLE official_scores (
    id         BIGINT      NOT NULL,
    student_id BIGINT      NOT NULL,
    exam_date  DATE        NOT NULL,
    score      INT         NOT NULL,
    saved_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_official_score_student_date UNIQUE (student_id, exam_date),
    CONSTRAINT fk_official_score_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE = InnoDB;

CREATE TABLE official_scores_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO official_scores_seq (next_val) VALUES (1);
