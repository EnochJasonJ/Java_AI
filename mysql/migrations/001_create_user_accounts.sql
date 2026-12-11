USE secure_genai;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email)
) ENGINE=InnoDB;

INSERT INTO users (id, email, password_hash, enabled)
SELECT DISTINCT s.user_id, CONCAT('legacy-', s.user_id, '@invalid.local'), '!', FALSE
FROM ai_chat_sessions s
LEFT JOIN users u ON u.id = s.user_id
WHERE s.user_id > 0 AND u.id IS NULL;

ALTER TABLE ai_chat_sessions
    ADD CONSTRAINT fk_ai_chat_sessions_user
    FOREIGN KEY (user_id) REFERENCES users (id)
    ON DELETE CASCADE;
