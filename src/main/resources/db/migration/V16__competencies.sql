-- V16: a sub-category can be a competency of its subject, such as "Pourcentages" in "Calcul".
-- Existing categories keep their meaning.

ALTER TABLE category ADD COLUMN competency BIT NOT NULL DEFAULT 0;
