CREATE DATABASE IF NOT EXISTS secure_genai
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE secure_genai;

CREATE TABLE IF NOT EXISTS ai_chat_sessions (
    id VARCHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_ai_chat_sessions_user_id (user_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ai_chat_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id VARCHAR(36) NOT NULL,
    role ENUM('USER', 'ASSISTANT') NOT NULL,
    content TEXT NOT NULL,
    citations_json JSON NULL,
    tokens_used INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_ai_chat_messages_session_id_created_at (session_id, created_at),
    CONSTRAINT fk_ai_chat_messages_session
        FOREIGN KEY (session_id) REFERENCES ai_chat_sessions (id)
        ON DELETE CASCADE
) ENGINE=InnoDB;
