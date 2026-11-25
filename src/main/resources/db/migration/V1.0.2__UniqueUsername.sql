-- Remove duplicate usernames keeping the lowest id, then enforce uniqueness
DELETE FROM users
WHERE id NOT IN (
    SELECT MIN(id) FROM users GROUP BY username
);

ALTER TABLE users
    ADD CONSTRAINT uq_users_username UNIQUE (username);
