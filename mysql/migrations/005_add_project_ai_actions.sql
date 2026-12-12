USE secure_genai;

ALTER TABLE ai_pending_actions
    ADD COLUMN project_id VARCHAR(36) NULL AFTER task_title,
    ADD CONSTRAINT fk_ai_pending_actions_project
        FOREIGN KEY (project_id) REFERENCES projects (id)
        ON DELETE SET NULL;
