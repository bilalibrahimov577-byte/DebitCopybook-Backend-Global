package com.example.DebitCopybook.service;

import com.example.DebitCopybook.dao.entity.UserEntity;
import com.example.DebitCopybook.dao.repository.DebtRepository;
import com.example.DebitCopybook.dao.repository.RecurringDebtRepository;
import com.example.DebitCopybook.dao.repository.UserRepository;
import com.example.DebitCopybook.exception.UserNotFoundException;
import com.example.DebitCopybook.model.enums.RecurringDebtStatus;
import com.example.DebitCopybook.model.enums.SubscriptionPlan;
import com.example.DebitCopybook.model.response.SubscriptionInfoResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Borc limitinin yeganə hesablandığı yer: sadə, təkrarlanan və qarşılıqlı borclar birlikdə. */
@Service
@RequiredArgsConstructor
public class DebtLimitService {

    private static final int ADMIN_MIN_LIMIT = 100;
    private static final String CONTACT_EMAIL = "borcdefteri@gmail.com";

    private final DebtRepository debtRepository;
    private final RecurringDebtRepository recurringDebtRepository;
    private final UserRepository userRepository;
    private final SubscriptionService subscriptionService;

    /** Limit dolubsa istifadəçiyə göstəriləcək mesajı qaytarır, yer varsa boş qaytarır. */
    @Transactional
    public Optional<String> findLimitProblem(UserEntity user) {
        long used = countUsed(user.getId());
        if (used < limitOf(user)) {
            return Optional.empty();
        }

        // Abunəlik Google-da yenilənib, bizə hələ çatmaya bilər: rədd etməzdən əvvəl yoxlayırıq
        subscriptionService.refreshIfExpired(user.getId());
        int limit = limitOf(user);
        if (used < limit) {
            return Optional.empty();
        }
        return Optional.of(buildMessage(used, limit));
    }

    /** Premium ekranı üçün. Abunəliyi hər dəfə Google-dan yoxlayır. */
    @Transactional
    public SubscriptionInfoResponseDto getInfo(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("İstifadəçi tapılmadı"));
        subscriptionService.refreshFromGoogle(userId);

        long used = countUsed(userId);
        int limit = limitOf(user);
        Optional<SubscriptionPlan> next = SubscriptionPlan.nextFor(used, limit);

        return SubscriptionInfoResponseDto.builder()
                .usedCount(used)
                .debtLimit(limit)
                .activeProductId(subscriptionService.getActivePlan(userId)
                        .map(SubscriptionPlan::getProductId).orElse(null))
                .nextProductId(next.map(SubscriptionPlan::getProductId).orElse(null))
                .nextDebtLimit(next.map(SubscriptionPlan::getDebtLimit).orElse(null))
                .contactEmail(next.isPresent() ? null : CONTACT_EMAIL)
                .build();
    }

    private long countUsed(Long userId) {
        return debtRepository.countForLimit(userId)
                + recurringDebtRepository.countByUserIdAndStatus(userId, RecurringDebtStatus.ACTIVE);
    }

    private int limitOf(UserEntity user) {
        int limit = subscriptionService.getActivePlan(user.getId())
                .map(SubscriptionPlan::getDebtLimit)
                .orElse(SubscriptionPlan.FREE_LIMIT);
        return user.isAdmin() ? Math.max(limit, ADMIN_MIN_LIMIT) : limit;
    }

    // DİQQƏT: tətbiq premium pəncərəsini mətndəki "limit" sözünə görə açır, bu sözü silmə
    private String buildMessage(long used, int limit) {
        return SubscriptionPlan.nextFor(used, limit)
                .map(plan -> "Siz borc limitinə çatmısınız (" + used + "/" + limit + ").\n"
                        + plan.getDebtLimit() + " borcluq paketə keçin: ayda cəmi " + plan.getPriceText() + ".\n"
                        + "Bu paketi görmürsünüzsə, tətbiqi Play Marketdən yeniləyin.")
                .orElse("Siz maksimum borc limitinə çatmısınız (" + used + "/" + limit + ").\n"
                        + "Daha böyük limit üçün bizimlə əlaqə saxlayın: " + CONTACT_EMAIL);
    }
}
