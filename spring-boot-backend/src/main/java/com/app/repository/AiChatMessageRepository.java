package com.app.repository;

import com.app.entity.AiChatMessage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {
    List<AiChatMessage> findAllBySessionIdOrderByCreatedAtAscIdAsc(String sessionId);
}
