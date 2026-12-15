package com.example.DebitCopybook.dao.repository;

import com.example.DebitCopybook.dao.entity.NotificationOutboxEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificationOutboxRepository extends JpaRepository<NotificationOutboxEntity, Long> {

    boolean existsByDedupKey(String dedupKey);

    List<NotificationOutboxEntity> findAllByStatusAndCreatedAtAfter(String status, LocalDateTime from);

    @Transactional
    void deleteByCreatedAtBefore(LocalDateTime cutoff);
}
