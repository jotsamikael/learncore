-- V10: one row per mini-game played. The unique key makes it impossible to count a resent game twice.
CREATE TABLE mini_game_results (
    id               BIGINT       NOT NULL,
    student_id       BIGINT       NOT NULL,
    client_result_id VARCHAR(64)  NOT NULL,
    game             ENUM ('DIVISIBILITY','LETTER_RANK','MENTAL_MATH','PRIMES') NOT NULL,
    score            INT          NOT NULL,
    correct_answers  INT          NOT NULL,
    total_questions  INT          NOT NULL,
    duration_seconds INT          NOT NULL,
    played_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_mini_game_result_client  UNIQUE (student_id, client_result_id),
    CONSTRAINT fk_mini_game_result_student FOREIGN KEY (student_id) REFERENCES students (id),
    INDEX idx_mini_game_result_student_game (student_id, game)
) ENGINE = InnoDB;

CREATE TABLE mini_game_results_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO mini_game_results_seq (next_val) VALUES (1);
