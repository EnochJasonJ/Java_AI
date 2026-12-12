package com.app.repository;

import com.app.entity.TaskItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<TaskItem, String> {
    List<TaskItem> findAllByUserIdOrderByDueDateAscUpdatedAtDesc(Long userId);

    List<TaskItem> findTop31ByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<TaskItem> findByIdAndUserId(String id, Long userId);

    List<TaskItem> findAllByProjectIdAndUserId(String projectId, Long userId);
}
