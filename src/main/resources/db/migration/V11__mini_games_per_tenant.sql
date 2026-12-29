-- V11: each tenant has its own mini-games. The app only knows the game types, not their content.

-- The checks matter because the games are still added by hand, without the app's validation.
CREATE TABLE mini_games (
    id                 BIGINT       NOT NULL,
    uuid               VARCHAR(255) NOT NULL,
    tenant_id          BIGINT       NOT NULL,
    name               VARCHAR(100) NOT NULL,
    game_type          ENUM ('CALCULATION','SPEED_QUIZ') NOT NULL,
    duration_seconds   INT          NOT NULL,
    display_order      INT          NOT NULL DEFAULT 0,
    category_id        BIGINT       NULL,
    operations         VARCHAR(60)  NULL,
    max_number         INT          NULL,
    is_activated       BIT          NOT NULL DEFAULT 1,
    is_deleted         BIT          NOT NULL DEFAULT 0,
    version            BIGINT       NOT NULL DEFAULT 0,
    created_by         BIGINT       NULL,
    created_date       DATETIME(6)  NOT NULL,
    last_modified_by   BIGINT       NULL,
    last_modified_date DATETIME(6)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_mini_game_uuid     UNIQUE (uuid),
    CONSTRAINT fk_mini_game_tenant   FOREIGN KEY (tenant_id) REFERENCES tenants (id),
    CONSTRAINT fk_mini_game_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT ck_mini_game_duration CHECK (duration_seconds BETWEEN 10 AND 3600),
    CONSTRAINT ck_mini_game_settings CHECK (
        (game_type = 'SPEED_QUIZ' AND operations IS NULL AND max_number IS NULL)
        OR (game_type = 'CALCULATION' AND category_id IS NULL
            AND operations IS NOT NULL AND max_number IS NOT NULL AND max_number >= 2
            AND REGEXP_LIKE(operations,
                '^(ADDITION|SUBTRACTION|MULTIPLICATION|DIVISION)(,(ADDITION|SUBTRACTION|MULTIPLICATION|DIVISION))*$', 'c')))
) ENGINE = InnoDB;

-- Mental math was the only V10 game that still exists: tenants that played it keep the game and its results
INSERT INTO mini_games (id, uuid, tenant_id, name, game_type, duration_seconds, operations, max_number, created_date)
SELECT ROW_NUMBER() OVER (ORDER BY t.tenant_id), CONCAT('mg_', REPLACE(UUID(), '-', '')), t.tenant_id,
       'Calcul mental', 'CALCULATION', 60, 'ADDITION,SUBTRACTION,MULTIPLICATION,DIVISION', 20, NOW(6)
FROM (SELECT DISTINCT u.tenant_id
      FROM mini_game_results r JOIN users u ON u.id = r.student_id
      WHERE r.game = 'MENTAL_MATH') t;

-- Hibernate uses the 50 ids up to next_val, so they must start after the ids given above
CREATE TABLE mini_games_seq (next_val BIGINT) ENGINE = InnoDB;
INSERT INTO mini_games_seq (next_val) SELECT IF(COUNT(*) = 0, 1, COUNT(*) + 50) FROM mini_games;

ALTER TABLE mini_game_results ADD COLUMN mini_game_id BIGINT NULL;

UPDATE mini_game_results r
    JOIN users u ON u.id = r.student_id
    JOIN mini_games g ON g.tenant_id = u.tenant_id
SET r.mini_game_id = g.id
WHERE r.game = 'MENTAL_MATH';

DELETE FROM mini_game_results WHERE mini_game_id IS NULL;

ALTER TABLE mini_game_results
    DROP INDEX idx_mini_game_result_student_game,
    DROP COLUMN game,
    MODIFY COLUMN mini_game_id BIGINT NOT NULL,
    ADD INDEX idx_mini_game_result_student_game (student_id, mini_game_id),
    ADD CONSTRAINT fk_mini_game_result_game FOREIGN KEY (mini_game_id) REFERENCES mini_games (id);
