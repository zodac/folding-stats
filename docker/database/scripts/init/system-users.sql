-- Read the credentials when the database is first created, so they are never stored in the docker image
\getenv admin_username ADMIN_USERNAME
\getenv admin_password ADMIN_PASSWORD
\getenv read_only_username READ_ONLY_USERNAME
\getenv read_only_password READ_ONLY_PASSWORD

-- Enable the pgcrypto extension
CREATE EXTENSION pgcrypto;

-- System users who can update/create/delete
CREATE TABLE system_users (
    user_name TEXT NOT NULL PRIMARY KEY,
    user_password_hash TEXT NOT NULL,
    roles TEXT[] DEFAULT '{}'
);

INSERT INTO system_users (user_name, user_password_hash, roles)
VALUES
(:'admin_username', crypt(:'admin_password', gen_salt('bf')), ARRAY ['admin']),
(:'read_only_username', crypt(:'read_only_password', gen_salt('bf')), ARRAY ['read-only']);
