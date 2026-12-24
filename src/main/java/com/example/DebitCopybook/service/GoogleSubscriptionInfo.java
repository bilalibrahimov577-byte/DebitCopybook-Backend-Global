package com.example.DebitCopybook.service;

import java.time.LocalDateTime;

/** Google Play-in abunəlik haqqında cavabının bizə lazım olan hissəsi. */
public record GoogleSubscriptionInfo(
        String productId,
        LocalDateTime expiryTime,     // Bakı vaxtı
        boolean entitled,             // istifadəçinin hazırda paketdən istifadə haqqı varmı
        boolean acknowledged,
        String linkedPurchaseToken) { // paket dəyişəndə əvəz olunan köhnə token
}

