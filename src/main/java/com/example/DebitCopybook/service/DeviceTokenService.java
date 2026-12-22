package com.example.DebitCopybook.service;

import com.example.DebitCopybook.dao.entity.DeviceTokenEntity;
import com.example.DebitCopybook.dao.repository.DeviceTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final DeviceTokenRepository repository;

    // Token başqa istifadəçidə idisə, yeni istifadəçiyə keçir
    @Transactional
    public void register(Long userId, String token) {
        repository.save(new DeviceTokenEntity(
                token, userId, LocalDateTime.now(ZoneId.of("Asia/Baku"))));
    }

    @Transactional
    public void remove(Long userId, String token) {
        repository.deleteByTokenAndUserId(token, userId);
    }
}
