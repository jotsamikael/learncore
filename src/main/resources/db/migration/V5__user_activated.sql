-- V5: "email address confirmed" (activated) is now separate from "blocked by an admin" (account_locked).
-- Until now a new student was stored as locked, so the two could not be told apart.
ALTER TABLE users ADD COLUMN activated BIT NOT NULL DEFAULT 1;

-- Students who registered but never activated: locked, no used activation code, and never modified by a
-- logged-in user. When an admin blocks an account last_modified_by is set, so blocked students stay blocked.
UPDATE users u
    JOIN students s ON s.id = u.id
SET u.activated = 0, u.account_locked = 0
WHERE u.account_locked = 1
  AND u.last_modified_by IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM tokens t
    WHERE t.user_id = u.id AND t.purpose = 'ACCOUNT_ACTIVATION' AND t.validated_at IS NOT NULL
  );

-- From now on the application always sets the value
ALTER TABLE users ALTER COLUMN activated DROP DEFAULT;
