package com.example.DebitCopybook.controller;

import com.example.DebitCopybook.dao.entity.UserEntity;
import com.example.DebitCopybook.model.response.SubscriptionInfoResponseDto;
import com.example.DebitCopybook.service.DebtLimitService;
import com.example.DebitCopybook.service.SubscriptionService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/subscription")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;
    private final DebtLimitService debtLimitService;

    @PostMapping("/verify")
    public ResponseEntity<String> verifySubscription(@RequestBody SubscriptionRequest request) {
        subscriptionService.activateOrUpdateSubscription(currentUserId(), request.getPurchaseToken());
        return ResponseEntity.ok("Abunəlik uğurla aktivləşdirildi.");
    }

    // Köhnə tətbiq versiyaları istifadə edir, cavabın formasını dəyişmə
    @GetMapping("/status")
    public ResponseEntity<Boolean> getSubscriptionStatus() {
        return ResponseEntity.ok(subscriptionService.hasActiveSubscription(currentUserId()));
    }

    // Yeni tətbiq versiyası üçün: limit, istifadə olunan say və təklif olunan paket
    @GetMapping("/info")
    public ResponseEntity<SubscriptionInfoResponseDto> getSubscriptionInfo() {
        return ResponseEntity.ok(debtLimitService.getInfo(currentUserId()));
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return ((UserEntity) auth.getPrincipal()).getId();
    }
}

@Data
class SubscriptionRequest {
    private String purchaseToken;
    private String subscriptionId; // köhnə versiyalar göndərir, istifadə olunmur: paketin adı Google-dan gəlir
}





//package com.example.DebitCopybook.controller;
//
//import com.example.DebitCopybook.dao.entity.UserEntity;
//import com.example.DebitCopybook.service.SubscriptionService;
//import lombok.Data;
//import lombok.RequiredArgsConstructor;
//import org.springframework.http.ResponseEntity;
//import org.springframework.security.core.Authentication;
//import org.springframework.security.core.context.SecurityContextHolder;
//import org.springframework.web.bind.annotation.*;
//
//@RestController
//@RequestMapping("/api/subscription")
//@RequiredArgsConstructor
//@CrossOrigin(origins = "*")
//public class SubscriptionController {
//
//    private final SubscriptionService subscriptionService;
//
//    @PostMapping("/verify")
//    public ResponseEntity<String> verifySubscription(@RequestBody SubscriptionRequest request) {
//        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
//        Long userId = ((UserEntity) auth.getPrincipal()).getId();
//
//        subscriptionService.activateOrUpdateSubscription(userId, request.getPurchaseToken(), request.getSubscriptionId());
//        return ResponseEntity.ok("Abunəlik uğurla aktivləşdirildi.");
//    }
//
//    @GetMapping("/status")
//    public ResponseEntity<Boolean> getSubscriptionStatus() {
//        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
//        Long userId = ((UserEntity) auth.getPrincipal()).getId();
//
//        return ResponseEntity.ok(subscriptionService.hasActiveSubscription(userId));
//    }
//}
//
//@Data
//class SubscriptionRequest {
//    private String purchaseToken;
//    private String subscriptionId;
//}
