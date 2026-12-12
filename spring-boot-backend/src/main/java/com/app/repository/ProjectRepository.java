package com.app.repository;

import com.app.entity.ProjectItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<ProjectItem, String> {
    List<ProjectItem> findAllByUserIdOrderByUpdatedAtDesc(Long userId);

    List<ProjectItem> findTop31ByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<ProjectItem> findByIdAndUserId(String id, Long userId);
}
