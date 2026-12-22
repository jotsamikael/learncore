-- V2: data-integrity hardening.
--
-- MySQL runs DDL outside transactions: if a statement fails, the earlier ones stay applied.
-- Before running this on a database with real data, check that these queries return no rows,
-- otherwise the unique constraints below cannot be created:
--   SELECT tenant_id, user_id, question_id, COUNT(*) FROM bookmark GROUP BY 1, 2, 3 HAVING COUNT(*) > 1;
--   SELECT tenant_id, quiz_date, COUNT(*) FROM daily_quiz GROUP BY 1, 2 HAVING COUNT(*) > 1;
--   SELECT tenant_id, week_start, COUNT(*) FROM weekly_quiz GROUP BY 1, 2 HAVING COUNT(*) > 1;
--   SELECT tenant_id, slug, COUNT(*) FROM category GROUP BY 1, 2 HAVING COUNT(*) > 1;
--   SELECT tenant_id, code, COUNT(*) FROM language GROUP BY 1, 2 HAVING COUNT(*) > 1;

-- 1. Optimistic locking (@Version) and nullable created_by (rows created without a logged-in user)
ALTER TABLE bookmark               ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE category               ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE daily_quiz             ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE file_upload            ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE grading_criteria       ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE language               ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE leaderboard_entry      ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE lesson                 ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE question               ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE question_option        ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE quiz_session           ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE weekly_quiz            ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE written_answer_configs ADD COLUMN version BIGINT NOT NULL DEFAULT 0, MODIFY COLUMN created_by BIGINT NULL;
ALTER TABLE users                  ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE user_question_stats    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- 2. Repair rows written while Lombok @Builder ignored field defaults (missing @Builder.Default)
UPDATE students SET subscription_type = 'FREE' WHERE subscription_type IS NULL;
UPDATE students SET level = 1 WHERE level = 0;
UPDATE user_question_stats SET mastery_score = 0 WHERE mastery_score IS NULL;
UPDATE user_question_stats SET sm2_interval = 1 WHERE sm2_interval IS NULL;
UPDATE user_question_stats SET sm2_easiness = 2.50 WHERE sm2_easiness IS NULL;
UPDATE user_question_stats SET sm2_repetitions = 0 WHERE sm2_repetitions IS NULL;

-- Databases built with ddl-auto=update created these as NULL; the entities declare NOT NULL
ALTER TABLE daily_quiz_questions  MODIFY COLUMN display_order INT NOT NULL;
ALTER TABLE weekly_quiz_questions MODIFY COLUMN display_order INT NOT NULL;

-- 3. category / language / question now map tenant as a relation: add the foreign keys
ALTER TABLE category ADD CONSTRAINT fk_category_tenant FOREIGN KEY (tenant_id) REFERENCES tenants (id);
ALTER TABLE language ADD CONSTRAINT fk_language_tenant FOREIGN KEY (tenant_id) REFERENCES tenants (id);
ALTER TABLE question ADD CONSTRAINT fk_question_tenant FOREIGN KEY (tenant_id) REFERENCES tenants (id);

-- 4. Uniqueness the services already check, now guaranteed by the database (also under concurrent requests)
ALTER TABLE bookmark    ADD CONSTRAINT uk_bookmark_user_question  UNIQUE (tenant_id, user_id, question_id);
ALTER TABLE daily_quiz  ADD CONSTRAINT uk_daily_quiz_tenant_date  UNIQUE (tenant_id, quiz_date);
ALTER TABLE weekly_quiz ADD CONSTRAINT uk_weekly_quiz_tenant_week UNIQUE (tenant_id, week_start);
ALTER TABLE category    ADD CONSTRAINT uk_category_tenant_slug    UNIQUE (tenant_id, slug);
ALTER TABLE language    ADD CONSTRAINT uk_language_tenant_code    UNIQUE (tenant_id, code);
