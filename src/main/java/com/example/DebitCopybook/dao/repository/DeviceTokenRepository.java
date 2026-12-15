package com.example.DebitCopybook.dao.repository;

import com.example.DebitCopybook.dao.entity.DeviceTokenEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface DeviceTokenRepository extends JpaRepository<DeviceTokenEntity, String> {

    List<DeviceTokenEntity> findAllByUserId(Long userId);

    void deleteByTokenAndUserId(String token, Long userId);

    @Transactional
    void deleteByUpdatedAtBefore(java.time.LocalDateTime cutoff);
}
