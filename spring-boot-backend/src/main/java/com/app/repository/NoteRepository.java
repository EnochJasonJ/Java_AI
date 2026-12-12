package com.app.repository;

import com.app.entity.NoteItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NoteRepository extends JpaRepository<NoteItem, String> {
    List<NoteItem> findAllByUserIdOrderByUpdatedAtDesc(Long userId);

    Optional<NoteItem> findByIdAndUserId(String id, Long userId);
}
