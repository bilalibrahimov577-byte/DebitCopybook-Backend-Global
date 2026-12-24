package com.example.DebitCopybook.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionInfoResponseDto {

    private long usedCount;         // limitə daxil olan borcların cəmi
    private int debtLimit;          // hazırkı limit
    private String activeProductId; // aktiv paket, yoxdursa null
    private String nextProductId;   // təklif olunan paket, yoxdursa null
    private Integer nextDebtLimit;  // təklif olunan paketin limiti, yoxdursa null
    private String contactEmail;    // yalnız daha böyük paket olmayanda doludur
}

