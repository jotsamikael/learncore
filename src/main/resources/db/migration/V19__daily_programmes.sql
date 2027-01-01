-- V19: what each student is asked to do each day. The steps no longer change once one of them is started.

CREATE TABLE daily_programmes (
    id             BIGINT NOT NULL,
    student_id     BIGINT NOT NULL,
    programme_date DATE   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_daily_programme_student_date UNIQUE (student_id, programme_date),
    CONSTRAINT fk_daily_programme_student FOREIGN KEY (student_id) REFERENCES students (id)
) ENGINE = InnoDB;

CREATE TABLE daily_programmes_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO daily_programmes_seq (next_val) VALUES (1);

CREATE TABLE daily_programme_items (
    id              BIGINT       NOT NULL,
    uuid            VARCHAR(255) NOT NULL,
    programme_id    BIGINT       NOT NULL,
    display_order   INT          NOT NULL,
    item_type       ENUM ('COMPETENCY','DAILY_QUIZ','LESSON','REVIEW') NOT NULL,
    question_count  INT          NULL,
    minutes         INT          NOT NULL,
    category_id     BIGINT       NULL,
    lesson_id       BIGINT       NULL,
    daily_quiz_id   BIGINT       NULL,
    quiz_session_id BIGINT       NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_programme_item_uuid UNIQUE (uuid),
    CONSTRAINT fk_programme_item_programme  FOREIGN KEY (programme_id)    REFERENCES daily_programmes (id),
    CONSTRAINT fk_programme_item_category   FOREIGN KEY (category_id)     REFERENCES category (id),
    CONSTRAINT fk_programme_item_lesson     FOREIGN KEY (lesson_id)       REFERENCES lesson (id),
    CONSTRAINT fk_programme_item_daily_quiz FOREIGN KEY (daily_quiz_id)   REFERENCES daily_quiz (id),
    CONSTRAINT fk_programme_item_session    FOREIGN KEY (quiz_session_id) REFERENCES quiz_session (id)
) ENGINE = InnoDB;

CREATE TABLE daily_programme_items_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO daily_programme_items_seq (next_val) VALUES (1);
