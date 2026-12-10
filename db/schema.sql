-- GameFlix User Service: USERS table (from the Module 3 ERD).
-- Hibernate creates this automatically (ddl-auto=update); this file documents
-- the column types and constraints, and can be run by hand instead.

CREATE TABLE IF NOT EXISTS users (
    user_id           BIGINT       NOT NULL AUTO_INCREMENT,
    email             VARCHAR(255) NOT NULL,
    password_hash     VARCHAR(255) NOT NULL,   -- sized for the hash ({bcrypt} = 68 chars), not the password
    display_name      VARCHAR(100) NOT NULL,
    subscription_tier VARCHAR(20)  NOT NULL,   -- 'FREE' placeholder until the business model is decided
    created_at        DATETIME(6)  NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_users_email UNIQUE (email)   -- uniqueness enforced by the database (drives the 409)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
