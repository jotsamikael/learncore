-- V4: a user's email is unique inside a tenant instead of across all of LearnCore.
--
-- Platform users have no tenant (tenant_id IS NULL). MySQL treats NULLs as different values in a
-- unique index, so they are indexed as tenant 0 to keep their emails unique among themselves.
-- Requires MySQL 8.0.13+ (functional index).
ALTER TABLE users ADD UNIQUE INDEX uk_users_tenant_email ((COALESCE(tenant_id, 0)), email);

-- The old global index is named differently depending on how the database was created
-- (UK6dotkott2kjsp8vw4d0m25fb7 or uq_user_email), so look its name up. Does nothing if there is none.
SET @old_index = (
    SELECT MIN(index_name) FROM (
        SELECT index_name AS index_name
        FROM information_schema.statistics
        WHERE table_schema = DATABASE() AND table_name = 'users' AND non_unique = 0
        GROUP BY index_name
        HAVING COUNT(*) = 1 AND MAX(column_name) = 'email'
    ) AS email_only
);
SET @drop_old_index = IF(@old_index IS NULL, 'DO 0', CONCAT('ALTER TABLE users DROP INDEX `', @old_index, '`'));
PREPARE stmt FROM @drop_old_index;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
