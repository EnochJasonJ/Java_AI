package com.app.repository;

import com.app.entity.AiChatSession;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiChatSessionRepository extends JpaRepository<AiChatSession, String> {
    Optional<AiChatSession> findByIdAndUserId(String id, Long userId);
}
