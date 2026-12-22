package com.example.DebitCopybook.scheduler;

import com.example.DebitCopybook.dao.entity.DeviceTokenEntity;
import com.example.DebitCopybook.dao.entity.NotificationOutboxEntity;
import com.example.DebitCopybook.dao.entity.UserEntity;
import com.example.DebitCopybook.dao.repository.DeviceTokenRepository;
import com.example.DebitCopybook.dao.repository.NotificationOutboxRepository;
import com.example.DebitCopybook.dao.repository.UserRepository;
import com.example.DebitCopybook.service.FcmSender;
import com.example.DebitCopybook.service.ReminderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationScheduler {

    private static final ZoneId BAKU_ZONE = ZoneId.of("Asia/Baku");

    private final DeviceTokenRepository tokenRepository;
    private final NotificationOutboxRepository outboxRepository;
    private final UserRepository userRepository;
    private final ReminderService reminderService;
    private final FcmSender fcmSender;

    @Value("${notifications.enabled:false}")
    private boolean enabled;

    @Value("${notifications.admin-only:true}")
    private boolean adminOnly;

    @Scheduled(cron = "${notifications.cron:0 0 10 * * *}", zone = "Asia/Baku")
   //@Scheduled(cron = "${notifications.cron:0 55 13 * * *}", zone = "Asia/Baku")
    public void daily() {
        if (!enabled) return;
        LocalDate today = LocalDate.now(BAKU_ZONE);
        outboxRepository.deleteByCreatedAtBefore(today.minusDays(30).atStartOfDay());

       tokenRepository.deleteByUpdatedAtBefore(today.minusDays(90).atStartOfDay());

        List<Long> userIds = tokenRepository.findAll().stream()
                .map(DeviceTokenEntity::getUserId).distinct().toList();

        for (Long userId : userIds) {
            try {
                prepare(userId, today);
            } catch (Exception e) {
                log.error("Xatırlatma hazırlanmadı, userId={}", userId, e);
            }
        }
        sendPending();
    }

    // Uğursuz göndərişlər üçün təkrar cəhd
    @Scheduled(cron = "0 30 10,11 * * *", zone = "Asia/Baku")
    public void retry() {
        if (enabled) sendPending();
    }

    private void prepare(Long userId, LocalDate today) {
        if (adminOnly && !userRepository.findById(userId).map(UserEntity::isAdmin).orElse(false)) {
            return;
        }
        String key = userId + ":" + today;
        if (outboxRepository.existsByDedupKey(key)) return;

        List<String> lines = reminderService.linesFor(userId, today);
        if (lines.isEmpty()) return;

        String body = lines.size() == 1
                ? lines.get(0)
                : lines.size() + " xatırlatma var:\n"
                + String.join("\n", lines.subList(0, Math.min(3, lines.size())))
                + (lines.size() > 3 ? "\nvə daha " + (lines.size() - 3) : "");

        outboxRepository.save(NotificationOutboxEntity.builder()
                .userId(userId)
                .title("Borc Dəftəri")
                .body(body)
                .dedupKey(key)
                .status("PENDING")
                .attempts(0)
                .createdAt(LocalDateTime.now(BAKU_ZONE))
                .build());
    }

    private synchronized void sendPending() {
        LocalDateTime todayStart = LocalDate.now(BAKU_ZONE).atStartOfDay();

        for (NotificationOutboxEntity n : outboxRepository
                .findAllByStatusAndCreatedAtAfter("PENDING", todayStart)) {
            boolean sent = false;
            for (DeviceTokenEntity t : tokenRepository.findAllByUserId(n.getUserId())) {
                FcmSender.Result result = fcmSender.send(t.getToken(), n.getTitle(), n.getBody());
                if (result == FcmSender.Result.SENT) sent = true;
                if (result == FcmSender.Result.INVALID_TOKEN) tokenRepository.deleteById(t.getToken());
            }
            n.setAttempts(n.getAttempts() + 1);
            if (sent) {
                n.setStatus("SENT");
                n.setSentAt(LocalDateTime.now(BAKU_ZONE));
            } else if (n.getAttempts() >= 3) {
                n.setStatus("FAILED");
            }
            outboxRepository.save(n);
        }
    }
}
