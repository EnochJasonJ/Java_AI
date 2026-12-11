USE secure_genai;

CREATE TABLE IF NOT EXISTS ai_pending_actions (
    id VARCHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    session_id VARCHAR(36) NOT NULL,
    operation_type VARCHAR(16) NOT NULL,
    task_id VARCHAR(36) NULL,
    task_title VARCHAR(255) NULL,
    title VARCHAR(255) NULL,
    description TEXT NULL,
    task_status VARCHAR(20) NULL,
    task_priority VARCHAR(20) NULL,
    due_date DATE NULL,
    clear_description BOOLEAN NOT NULL DEFAULT FALSE,
    clear_due_date BOOLEAN NOT NULL DEFAULT FALSE,
    pending_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    resolved_at TIMESTAMP NULL,
    PRIMARY KEY (id),
    INDEX idx_ai_pending_actions_owner_session_status
        (user_id, session_id, pending_status, expires_at),
    INDEX idx_ai_pending_actions_status_expiry (pending_status, expires_at),
    CONSTRAINT fk_ai_pending_actions_user
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_ai_pending_actions_session
        FOREIGN KEY (session_id) REFERENCES ai_chat_sessions (id)
        ON DELETE CASCADE
) ENGINE=InnoDB;
