package com.app.repository;

import com.app.entity.AiPendingAction;
import com.app.entity.AiPendingAction.ResolutionStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiPendingActionRepository extends JpaRepository<AiPendingAction, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select action from AiPendingAction action where action.id = :id and action.userId = :userId")
    Optional<AiPendingAction> findByIdAndUserIdForUpdate(
            @Param("id") String id,
            @Param("userId") Long userId);

    List<AiPendingAction> findAllBySessionIdAndUserIdAndResolutionStatusAndExpiresAtAfterOrderByCreatedAtAsc(
            String sessionId,
            Long userId,
            ResolutionStatus resolutionStatus,
            Instant now);
}
