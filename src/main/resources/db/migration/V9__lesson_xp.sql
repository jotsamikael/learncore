-- V9: completing a lesson earns XP. Lessons completed before this version earn nothing.
ALTER TABLE xp_events MODIFY COLUMN source ENUM ('LESSON','QUIZ_SESSION') NOT NULL;
