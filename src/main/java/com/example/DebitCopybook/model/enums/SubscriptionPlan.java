package com.example.DebitCopybook.model.enums;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;

/**
 * Abunəlik paketləri. Yeni paket əlavə etmək üçün bura bir sətir yaz və deploy et.
 * productId Play Console-dakı məhsul adı ilə hərfbəhərf eyni olmalıdır.
 */
public enum SubscriptionPlan {

    LIMIT_100("monthly_limit_100", 100, "1 manat"),
    LIMIT_200("monthly_limit_200", 200, "2 manat"),
    LIMIT_300("monthly_limit_300", 300, "3 manat");

    /** Abunəliyi olmayan istifadəçinin limiti. */
    public static final int FREE_LIMIT = 3;

    private final String productId;
    private final int debtLimit;
    private final String priceText; // yalnız mesaj mətni üçün; real qiyməti Google Play müəyyən edir

    SubscriptionPlan(String productId, int debtLimit, String priceText) {
        this.productId = productId;
        this.debtLimit = debtLimit;
        this.priceText = priceText;
    }

    public String getProductId() {
        return productId;
    }

    public int getDebtLimit() {
        return debtLimit;
    }

    public String getPriceText() {
        return priceText;
    }

    public static Optional<SubscriptionPlan> fromProductId(String productId) {
        return Arrays.stream(values()).filter(p -> p.productId.equals(productId)).findFirst();
    }

    /** Həm borc sayından, həm də hazırkı limitdən böyük olan ən kiçik paket. */
    public static Optional<SubscriptionPlan> nextFor(long usedCount, int currentLimit) {
        long threshold = Math.max(usedCount, currentLimit);
        return Arrays.stream(values())
                .filter(p -> p.debtLimit > threshold)
                .min(Comparator.comparingInt(SubscriptionPlan::getDebtLimit));
    }
}
