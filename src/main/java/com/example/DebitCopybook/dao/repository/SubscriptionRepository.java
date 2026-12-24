package com.example.DebitCopybook.dao.repository;

import com.example.DebitCopybook.dao.entity.SubscriptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, Long> {

    Optional<SubscriptionEntity> findByUserId(Long userId);

    // Bu ödəniş başqa istifadəçiyə bağlıdırmı?
    boolean existsByPurchaseTokenAndUserIdNot(String purchaseToken, Long userId);

    // Scheduler üçün: vaxtı bitmiş, amma hələ aktiv görünənlər
    List<SubscriptionEntity> findAllByExpiryTimeBeforeAndIsActiveTrue(LocalDateTime dateTime);
}





//package com.example.DebitCopybook.dao.repository;
//
//import com.example.DebitCopybook.dao.entity.SubscriptionEntity;
//import org.springframework.data.jpa.repository.JpaRepository;
//import org.springframework.stereotype.Repository;
//
//import java.util.List;
//import java.util.Optional;
//
////@Repository
////public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, Long> {
////    Optional<SubscriptionEntity> findByUserId(Long userId);
////    boolean existsByPurchaseToken(String purchaseToken);
////}
//
//
//@Repository
//public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, Long> {
//    Optional<SubscriptionEntity> findByUserId(Long userId);
//
//    // Scheduler üçün: Vaxtı bitmiş amma hələ də aktiv qalanları tapmaq üçün
//    List<SubscriptionEntity> findAllByExpiryTimeBeforeAndIsActiveTrue(java.time.LocalDateTime dateTime);
//}
