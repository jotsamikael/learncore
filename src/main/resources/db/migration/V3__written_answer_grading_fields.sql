-- V3: fields each grading strategy needs (see QuestionTypeValidator for which strategy uses which).

-- EXACT_MATCH: text vs number comparison, numeric tolerance; RUBRIC / AI: grader instructions
ALTER TABLE written_answer_configs
    ADD COLUMN answer_format enum ('NUMBER','TEXT') NOT NULL DEFAULT 'TEXT',
    ADD COLUMN numeric_tolerance decimal(12,4),
    ADD COLUMN grading_instructions TEXT;

-- EXACT_MATCH / SEMANTIC_SIMILARITY: alternative accepted answers
CREATE TABLE written_answer_accepted_answers (
    position integer NOT NULL,
    written_answer_config_id bigint NOT NULL,
    answer varchar(500) NOT NULL,
    PRIMARY KEY (position, written_answer_config_id),
    CHECK (position >= 0),
    CONSTRAINT fk_accepted_answer_config FOREIGN KEY (written_answer_config_id) REFERENCES written_answer_configs (id)
) engine=InnoDB;

-- KEYWORD_MATCH: synonyms (ANY) vs all required (ALL), and misconception keywords
ALTER TABLE grading_criteria
    ADD COLUMN keyword_match_mode enum ('ALL','ANY') NOT NULL DEFAULT 'ANY';

CREATE TABLE grading_criterion_forbidden_keywords (
    grading_criterion_id bigint NOT NULL,
    keyword varchar(255),
    CONSTRAINT uk_forbidden_keyword UNIQUE (grading_criterion_id, keyword),
    CONSTRAINT fk_forbidden_keyword_criterion FOREIGN KEY (grading_criterion_id) REFERENCES grading_criteria (id)
) engine=InnoDB;

-- minimumScoreThreshold now belongs to SEMANTIC_SIMILARITY only (the form used to send 0.7 for every strategy)
UPDATE written_answer_configs
SET minimum_score_threshold = NULL
WHERE grading_strategy <> 'SEMANTIC_SIMILARITY';

UPDATE written_answer_configs
SET minimum_score_threshold = 0.7
WHERE grading_strategy = 'SEMANTIC_SIMILARITY'
  AND (minimum_score_threshold IS NULL OR minimum_score_threshold <= 0 OR minimum_score_threshold > 1);
