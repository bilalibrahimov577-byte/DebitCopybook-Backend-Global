package com.example.DebitCopybook.service;

import com.example.DebitCopybook.dao.entity.SubscriptionEntity;
import com.example.DebitCopybook.dao.entity.UserEntity;
import com.example.DebitCopybook.dao.repository.SubscriptionRepository;
import com.example.DebitCopybook.dao.repository.UserRepository;
import com.example.DebitCopybook.exception.InvalidRequestException;
import com.example.DebitCopybook.exception.UserNotFoundException;
import com.example.DebitCopybook.model.enums.SubscriptionPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private static final ZoneOffset BAKU_OFFSET = ZoneOffset.ofHours(4);

    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final GooglePlayService googlePlayService;

    public boolean hasActiveSubscription(Long userId) {
        return getActivePlan(userId).isPresent();
    }

    /** Bazadakı məlumata görə aktiv paket. Google-a sorğu göndərmir. */
    public Optional<SubscriptionPlan> getActivePlan(Long userId) {
        return subscriptionRepository.findByUserId(userId)
                .filter(this::isActive)
                .map(this::planOf);
    }

    /** Alışı Google-da yoxlayır və istifadəçinin hesabına bağlayır. */
    @Transactional
    public void activateOrUpdateSubscription(Long userId, String purchaseToken) {
        if (purchaseToken == null || purchaseToken.isBlank()) {
            throw new InvalidRequestException("Ödəniş tokeni boşdur.");
        }

        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("İstifadəçi tapılmadı"));

        // Bir ödəniş yalnız bir hesaba bağlana bilər
        rejectIfOwnedByAnotherUser(purchaseToken, userId);

        GoogleSubscriptionInfo info = fetchForActivation(purchaseToken);
        if (!info.entitled()) {
            throw new InvalidRequestException("Ödəniş təsdiqlənmədi: abunəlik aktiv deyil və ya ödəniş hələ gözləmədədir.");
        }
        SubscriptionPlan newPlan = SubscriptionPlan.fromProductId(info.productId())
                .orElseThrow(() -> new InvalidRequestException("Naməlum abunəlik paketi: " + info.productId()));

        // Bu alış başqa hesabın abunəliyini əvəz edirsə, o hesabın paketini bura köçürmürük
        if (info.linkedPurchaseToken() != null) {
            rejectIfOwnedByAnotherUser(info.linkedPurchaseToken(), userId);
        }

        SubscriptionEntity subscription = subscriptionRepository.findByUserId(userId)
                .orElseGet(SubscriptionEntity::new);
        rejectIfBetterPlanIsActive(subscription, purchaseToken, info, newPlan);

        // Bitmə vaxtı eyni qalsa belə yazırıq: 100-dən 200-ə keçəndə tarix dəyişmir, paket dəyişir
        subscription.setUser(user);
        subscription.setPurchaseToken(purchaseToken);
        applyGoogleInfo(subscription, info);
        subscriptionRepository.save(subscription);
        log.info("İstifadəçi {}: {} paketi aktivdir, bitmə vaxtı {}", userId, info.productId(), info.expiryTime());

        if (!info.acknowledged()) {
            try {
                googlePlayService.acknowledge(info.productId(), purchaseToken);
            } catch (Exception e) {
                // Paket aktiv qalır. Tətbiqdəki completePurchase da alışı təsdiqləyir.
                log.error("İstifadəçi {}: alış Google-da təsdiqlənmədi (acknowledge)", userId, e);
            }
        }
    }

    /**
     * İstifadəçinin abunəliyini Google-dakı vəziyyətlə uyğunlaşdırır.
     * Google cavab verməsə, bazadakı məlumat dəyişmir.
     */
    @Transactional
    public void refreshFromGoogle(Long userId) {
        subscriptionRepository.findByUserId(userId).ifPresent(this::refresh);
    }

    /** Yalnız bazada bitmiş görünən abunəliyi Google-dan yoxlayır (yenilənmə bizə hələ çatmaya bilər). */
    @Transactional
    public void refreshIfExpired(Long userId) {
        subscriptionRepository.findByUserId(userId)
                .filter(sub -> !isActive(sub))
                .ifPresent(this::refresh);
    }

    /** Scheduler üçün. */
    @Transactional
    public void refreshById(Long subscriptionRowId) {
        subscriptionRepository.findById(subscriptionRowId).ifPresent(this::refresh);
    }

    private void refresh(SubscriptionEntity subscription) {
        if (subscription.getPurchaseToken() == null) {
            return;
        }
        try {
            applyGoogleInfo(subscription, googlePlayService.getSubscription(subscription.getPurchaseToken()));
            subscriptionRepository.save(subscription);
        } catch (Exception e) {
            log.error("Abunəlik ID {}: Google Play statusu oxunmadı, bazadakı məlumat dəyişmədi", subscription.getId(), e);
        }
    }

    private void applyGoogleInfo(SubscriptionEntity subscription, GoogleSubscriptionInfo info) {
        if (info.productId() != null) {
            subscription.setSubscriptionId(info.productId());
        }
        if (info.expiryTime() != null) {
            subscription.setExpiryTime(info.expiryTime());
        }
        subscription.setIsActive(info.entitled());
    }

    private GoogleSubscriptionInfo fetchForActivation(String purchaseToken) {
        try {
            return googlePlayService.getSubscription(purchaseToken);
        } catch (Exception e) {
            log.error("Google Play ödənişi yoxlanılarkən xəta", e);
            throw new InvalidRequestException("Ödəniş hazırda Google Play-də yoxlanıla bilmədi. Bir az sonra yenidən cəhd edin.");
        }
    }

    private void rejectIfOwnedByAnotherUser(String purchaseToken, Long userId) {
        if (subscriptionRepository.existsByPurchaseTokenAndUserIdNot(purchaseToken, userId)) {
            throw new InvalidRequestException("Bu abunəlik tətbiqdə başqa hesaba bağlıdır. Həmin Gmail hesabı ilə daxil olun.");
        }
    }

    /** Telefonda qalmış başqa kiçik abunəlik hesabdakı böyük paketi əvəz etməsin. */
    private void rejectIfBetterPlanIsActive(SubscriptionEntity current, String newToken,
                                            GoogleSubscriptionInfo info, SubscriptionPlan newPlan) {
        String currentToken = current.getPurchaseToken();
        if (currentToken == null
                || currentToken.equals(newToken)
                || currentToken.equals(info.linkedPurchaseToken())
                || !isActive(current)
                || newPlan.getDebtLimit() > planOf(current).getDebtLimit()) {
            return;
        }
        refresh(current);
        if (isActive(current)) {
            throw new InvalidRequestException("Hesabınızda artıq eyni və ya daha böyük paket aktivdir.");
        }
    }

    private boolean isActive(SubscriptionEntity subscription) {
        return Boolean.TRUE.equals(subscription.getIsActive())
                && subscription.getExpiryTime() != null
                && subscription.getExpiryTime().isAfter(LocalDateTime.now(BAKU_OFFSET));
    }

    private SubscriptionPlan planOf(SubscriptionEntity subscription) {
        // Tanınmayan köhnə yazılar əvvəlki kimi 100-lük sayılır
        return SubscriptionPlan.fromProductId(subscription.getSubscriptionId())
                .orElse(SubscriptionPlan.LIMIT_100);
    }
}




//package com.example.DebitCopybook.service;
//
//import com.example.DebitCopybook.dao.entity.SubscriptionEntity;
//import com.example.DebitCopybook.dao.entity.UserEntity;
//import com.example.DebitCopybook.dao.repository.SubscriptionRepository;
//import com.example.DebitCopybook.dao.repository.UserRepository;
//import com.example.DebitCopybook.exception.InvalidRequestException;
//import com.example.DebitCopybook.exception.UserNotFoundException;
//import com.google.api.services.androidpublisher.model.SubscriptionPurchase;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.time.Instant;
//import java.time.LocalDateTime;
//import java.time.ZoneOffset;
//
//@Slf4j
//@Service
//@RequiredArgsConstructor
//public class SubscriptionService {
//
//    private final SubscriptionRepository subscriptionRepository;
//    private final UserRepository userRepository;
//    private final GooglePlayService googlePlayService;
//
//    public boolean hasActiveSubscription(Long userId) {
//        return subscriptionRepository.findByUserId(userId)
//                .map(sub -> sub.getIsActive() && sub.getExpiryTime() != null &&
//                        sub.getExpiryTime().isAfter(LocalDateTime.now(ZoneOffset.ofHours(4))))
//                .orElse(false);
//    }
//
//    @Transactional
//    public void activateOrUpdateSubscription(Long userId, String purchaseToken, String subscriptionId) {
//        try {
//            // 1. Google-dan ən son məlumatı soruşuruq
//            SubscriptionPurchase purchaseInfo = googlePlayService.verifyAndAcknowledge(subscriptionId, purchaseToken);
//
//            // 2. Google-un qaytardığı yeni bitmə vaxtını alırıq
//            long expiryMillis = purchaseInfo.getExpiryTimeMillis();
//            LocalDateTime expiryDate = LocalDateTime.ofInstant(Instant.ofEpochMilli(expiryMillis), ZoneOffset.ofHours(4));
//
//            // 3. İstifadəçini tapırıq
//            UserEntity user = userRepository.findById(userId)
//                    .orElseThrow(() -> new UserNotFoundException("İstifadəçi tapılmadı"));
//
//            // 4. Əgər bu istifadəçinin artıq abunəlik rekordu varsa, onu yeniləyirik, yoxdursa yenisini yaradırıq
//            SubscriptionEntity subscription = subscriptionRepository.findByUserId(userId)
//                    .orElse(new SubscriptionEntity());
//
//            // Əgər bazadakı vaxt Google-dan gələn vaxtla eynidirsə, əlavə iş görməyə ehtiyac yoxdur
//            if (subscription.getExpiryTime() != null && subscription.getExpiryTime().equals(expiryDate)) {
//                log.info("İstifadəçi {} üçün abunəlik onsuz da günceldir.", userId);
//                return;
//            }
//
//            subscription.setUser(user);
//            subscription.setPurchaseToken(purchaseToken);
//            subscription.setSubscriptionId(subscriptionId);
//            subscription.setExpiryTime(expiryDate);
//            subscription.setIsActive(true);
//
//            subscriptionRepository.save(subscription);
//            log.info("İstifadəçi {} üçün abunəlik yeniləndi/aktiv edildi. Yeni bitmə vaxtı: {}", userId, expiryDate);
//
//        } catch (Exception e) {
//            log.error("Google Play ödənişi təsdiqlənərkən xəta baş verdi!", e);
//            throw new InvalidRequestException("Ödəniş təsdiqlənmədi: " + e.getMessage());
//        }
//    }
//
//}
