-- V14: written answers are graded by an AI in the background. The answers waiting are those with a next_grading_at.

ALTER TABLE quiz_session_answers
    ADD COLUMN grading_feedback TEXT        NULL,
    ADD COLUMN grading_attempts INT         NOT NULL DEFAULT 0,
    ADD COLUMN next_grading_at  DATETIME(6) NULL,
    ADD COLUMN excluded         BIT         NOT NULL DEFAULT 0,
    ADD INDEX idx_quiz_session_answer_next_grading (next_grading_at);

-- Quizzes submitted before this version and still waiting
UPDATE quiz_session_answers a
    JOIN quiz_session s ON s.id = a.quiz_session_id
SET a.next_grading_at = NOW(6)
WHERE s.status = 'GRADING' AND a.correct IS NULL;
