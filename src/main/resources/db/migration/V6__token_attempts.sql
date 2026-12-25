-- V6: counts how many times someone tried to use an emailed code, so that a 6-digit code cannot be guessed.
ALTER TABLE tokens ADD COLUMN attempts INT NOT NULL DEFAULT 0;
