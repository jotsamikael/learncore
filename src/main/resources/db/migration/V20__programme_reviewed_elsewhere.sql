-- V20: a REVIEW step is also done when the student reviewed everything in another training. This is only
-- visible on the day itself, so it is written down for the staff's follow-up of the last 7 days.

ALTER TABLE daily_programme_items ADD COLUMN reviewed_elsewhere BIT NOT NULL DEFAULT 0;
