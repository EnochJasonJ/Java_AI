USE secure_genai;

CREATE TABLE IF NOT EXISTS notes (
    id VARCHAR(36) NOT NULL,
    user_id BIGINT NOT NULL,
    task_id VARCHAR(36) NULL,
    project_id VARCHAR(36) NULL,
    title VARCHAR(255) NOT NULL,
    content MEDIUMTEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_notes_user_updated_at (user_id, updated_at),
    INDEX idx_notes_user_task (user_id, task_id),
    INDEX idx_notes_user_project (user_id, project_id),
    CONSTRAINT fk_notes_user
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE,
    CONSTRAINT fk_notes_task
        FOREIGN KEY (task_id) REFERENCES tasks (id)
        ON DELETE SET NULL,
    CONSTRAINT fk_notes_project
        FOREIGN KEY (project_id) REFERENCES projects (id)
        ON DELETE SET NULL
) ENGINE=InnoDB;
