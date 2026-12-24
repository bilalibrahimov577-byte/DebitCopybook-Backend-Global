package com.example.DebitCopybook.service;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.androidpublisher.AndroidPublisher;
import com.google.api.services.androidpublisher.model.SubscriptionPurchaseLineItem;
import com.google.api.services.androidpublisher.model.SubscriptionPurchaseV2;
import com.google.api.services.androidpublisher.model.SubscriptionPurchasesAcknowledgeRequest;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class GooglePlayService {

    private static final ZoneOffset BAKU_OFFSET = ZoneOffset.ofHours(4);

    // Ləğv edilmiş (CANCELED) abunəlik ödənilmiş müddətin sonuna qədər işləyir
    private static final Set<String> ENTITLED_STATES = Set.of(
            "SUBSCRIPTION_STATE_ACTIVE",
            "SUBSCRIPTION_STATE_IN_GRACE_PERIOD",
            "SUBSCRIPTION_STATE_CANCELED");

    private final String packageName = "com.bilalibrahimov.borcdefteri";

    private final AndroidPublisher androidPublisher;

    public GooglePlayService() throws Exception {
        // Render-də "Secret Files" bölməsində yaratdığın faylın yolu
        String filePath = "/etc/secrets/google-key.json";

        GoogleCredentials credentials;
        try (InputStream keyStream = new FileInputStream(filePath)) {
            credentials = GoogleCredentials.fromStream(keyStream)
                    .createScoped(Collections.singleton("https://www.googleapis.com/auth/androidpublisher"));
        }

        this.androidPublisher = new AndroidPublisher.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance(),
                new HttpCredentialsAdapter(credentials)
        ).setApplicationName("DebitCopybook").build();
    }

    /** Abunəliyin real vəziyyətini Google-dan oxuyur. Paketin adı da Google-dan gəlir, telefondan yox. */
    public GoogleSubscriptionInfo getSubscription(String purchaseToken) throws IOException {
        SubscriptionPurchaseV2 purchase = androidPublisher.purchases().subscriptionsv2()
                .get(packageName, purchaseToken).execute();
        return toInfo(purchase, Instant.now());
    }

    /** Alışı təsdiqləyir. 3 gün ərzində təsdiqlənməyən alışın pulunu Google geri qaytarır. */
    public void acknowledge(String productId, String purchaseToken) throws IOException {
        androidPublisher.purchases().subscriptions()
                .acknowledge(packageName, productId, purchaseToken, new SubscriptionPurchasesAcknowledgeRequest())
                .execute();
    }

    static GoogleSubscriptionInfo toInfo(SubscriptionPurchaseV2 purchase, Instant now) {
        List<SubscriptionPurchaseLineItem> items =
                purchase.getLineItems() == null ? List.of() : purchase.getLineItems();

        SubscriptionPurchaseLineItem item = items.stream()
                .filter(i -> i.getExpiryTime() != null)
                .max(Comparator.comparing(i -> Instant.parse(i.getExpiryTime())))
                .orElse(null);

        Instant expiry = item == null ? null : Instant.parse(item.getExpiryTime());
        boolean entitled = expiry != null
                && expiry.isAfter(now)
                && ENTITLED_STATES.contains(String.valueOf(purchase.getSubscriptionState()));

        return new GoogleSubscriptionInfo(
                item == null ? null : item.getProductId(),
                expiry == null ? null : LocalDateTime.ofInstant(expiry, BAKU_OFFSET),
                entitled,
                "ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED".equals(purchase.getAcknowledgementState()),
                purchase.getLinkedPurchaseToken());
    }
}



//package com.example.DebitCopybook.service;
//
//import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
//import com.google.api.client.json.gson.GsonFactory;
//import com.google.api.services.androidpublisher.AndroidPublisher;
//import com.google.api.services.androidpublisher.model.SubscriptionPurchase;
//import com.google.api.services.androidpublisher.model.SubscriptionPurchasesAcknowledgeRequest;
//import com.google.auth.http.HttpCredentialsAdapter;
//import com.google.auth.oauth2.GoogleCredentials;
//import org.springframework.stereotype.Service;
//
//import java.io.FileInputStream;
//import java.util.Collections;
//
//@Service
//public class GooglePlayService {
//
//    // Bura Flutter-də qeyd etdiyin paketin adını yazırsan (məsələn: com.example.debitcopybook)
//    private final String packageName = "com.bilalibrahimov.borcdefteri";
//
//    private final AndroidPublisher androidPublisher;
//
//    public GooglePlayService() throws Exception {
//        // Render-də "Secret Files" bölməsində yaratdığın faylın yolu
//        String filePath = "/etc/secrets/google-key.json";
//
//        // Faylı birbaşa path vasitəsilə oxuyuruq
//        GoogleCredentials credentials = GoogleCredentials.fromStream(
//                new FileInputStream(filePath)
//        ).createScoped(Collections.singleton("https://www.googleapis.com/auth/androidpublisher"));
//
//        this.androidPublisher = new AndroidPublisher.Builder(
//                GoogleNetHttpTransport.newTrustedTransport(),
//                GsonFactory.getDefaultInstance(),
//                new HttpCredentialsAdapter(credentials)
//        ).setApplicationName("DebitCopybook").build();
//    }
//
//    public SubscriptionPurchase verifyAndAcknowledge(String subscriptionId, String purchaseToken) throws Exception {
//        // Google-dan ödənişin statusunu çəkirik
//        SubscriptionPurchase purchase = androidPublisher.purchases().subscriptions()
//                .get(packageName, subscriptionId, purchaseToken).execute();
//
//        // Əgər hələ təsdiqlənməyibsə, TƏSDİQLƏYİRİK! (Refund-un qarşısı alınır)
//        if (purchase.getAcknowledgementState() != null && purchase.getAcknowledgementState() == 0) {
//            SubscriptionPurchasesAcknowledgeRequest ackRequest = new SubscriptionPurchasesAcknowledgeRequest();
//            androidPublisher.purchases().subscriptions()
//                    .acknowledge(packageName, subscriptionId, purchaseToken, ackRequest).execute();
//        }
//
//        return purchase;
//    }
//
//
//    /**
//     * Yalnız statusu oxumaq üçün - acknowledge etmir.
//     * Scheduler-də mövcud abunəliyin Google-dakı real vəziyyətini yoxlamaq üçün istifadə olunur.
//     */
//    public SubscriptionPurchase getSubscriptionStatus(String subscriptionId, String purchaseToken) throws Exception {
//        return androidPublisher.purchases().subscriptions()
//                .get(packageName, subscriptionId, purchaseToken).execute();
//    }
//}
//
//
