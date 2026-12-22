package com.example.DebitCopybook.dao.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "device_tokens",
        indexes = @Index(name = "idx_device_tokens_user", columnList = "user_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DeviceTokenEntity {

    // Token açardır: bir telefon yalnız bir istifadəçiyə bağlı olur
    @Id
    @Column(length = 512)
    private String token;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private LocalDateTime updatedAt;
}

