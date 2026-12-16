package com.example.DebitCopybook.service;

import com.example.DebitCopybook.dao.entity.DebtEntity;
import com.example.DebitCopybook.dao.entity.RecurringDebtEntity;
import com.example.DebitCopybook.dao.repository.DebtRepository;
import com.example.DebitCopybook.dao.repository.RecurringDebtRepository;
import com.example.DebitCopybook.model.enums.DebtStatus;
import com.example.DebitCopybook.model.enums.RecurringDebtStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.example.DebitCopybook.constants.DebtConstants.DEBT_TO_ME_DESCRIPTION;
import static com.example.DebitCopybook.constants.DebtConstants.MY_DEBT_DESCRIPTION;

@Service
@RequiredArgsConstructor
public class ReminderService {

    private static final Set<Integer> MONTH_DAYS = Set.of(1, 6, 11, 16, 21, 26);

    private static final int FLEXIBLE_AFTER_MONTHS = 6;
    private final DebtRepository debtRepository;
    private final RecurringDebtRepository recurringDebtRepository;

    public List<String> linesFor(Long userId, LocalDate today) {
        List<String> lines = new ArrayList<>();

        for (DebtEntity d : debtRepository.findPersonalDebtsIncludeNull(userId, DebtStatus.SIMPLE)) {
            addPersonal(lines, d, today);
        }
        for (RecurringDebtEntity r : recurringDebtRepository.findAllByUserIdOrderByStatusAscCreatedAtDesc(userId)) {
            if (r.getStatus() == RecurringDebtStatus.ACTIVE) {
                addRecurring(lines, r, today);
            }
        }
        return lines;
    }

//    private void addPersonal(List<String> lines, DebtEntity d, LocalDate today) {
//        if (Boolean.TRUE.equals(d.getIsFlexibleDueDate())
//                || d.getDueYear() == null || d.getDueMonth() == null
//                || d.getDueMonth() < 1 || d.getDueMonth() > 12
//                || d.getDebtAmount() == null || d.getDebtAmount().signum() <= 0
//                || !MONTH_DAYS.contains(today.getDayOfMonth())) {
//            return;
//        }
//        boolean mine = MY_DEBT_DESCRIPTION.equals(d.getDescription());
//        if (!mine && !DEBT_TO_ME_DESCRIPTION.equals(d.getDescription())) {
//            return;
//        }
//
//        long monthsLate = ChronoUnit.MONTHS.between(
//                YearMonth.of(d.getDueYear(), d.getDueMonth()), YearMonth.from(today));
//        String prefix = shortName(d.getDebtorName()) + ": " + money(d.getDebtAmount());
//
//        if (monthsLate == 0) {
//            lines.add(prefix + (mine ? " borcu bu ay ödəməlisiniz" : " borcun qaytarılma ayıdır"));
//        } else if (monthsLate == 1 || monthsLate == 2) {
//            lines.add(prefix + (mine ? " ödənişiniz gecikir" : " ödənişi gecikdirir"));
//        }
//    }

    private void addPersonal(List<String> lines, DebtEntity d, LocalDate today) {
        if (d.getDebtAmount() == null || d.getDebtAmount().signum() <= 0) {
            return;
        }
        boolean mine = MY_DEBT_DESCRIPTION.equals(d.getDescription());
        if (!mine && !DEBT_TO_ME_DESCRIPTION.equals(d.getDescription())) {
            return;
        }

      //  if (Boolean.TRUE.equals(d.getIsFlexibleDueDate())) {
        if (Boolean.TRUE.equals(d.getIsFlexibleDueDate())
                || d.getDueYear() == null || d.getDueMonth() == null) {
            addFlexible(lines, d, today, mine);
            return;
        }

        if (d.getDueYear() == null || d.getDueMonth() == null
                || d.getDueMonth() < 1 || d.getDueMonth() > 12
                || !MONTH_DAYS.contains(today.getDayOfMonth())) {
            return;
        }

        long monthsLate = ChronoUnit.MONTHS.between(
                YearMonth.of(d.getDueYear(), d.getDueMonth()), YearMonth.from(today));
        String prefix = shortName(d.getDebtorName()) + ": " + money(d.getDebtAmount());

        if (monthsLate == 0) {
            lines.add(prefix + (mine ? " borcu bu ay ödəməlisiniz" : " borcun qaytarılma ayıdır"));
        } else if (monthsLate == 1 || monthsLate == 2) {
            lines.add(prefix + (mine ? " ödənişiniz gecikir" : " ödənişi gecikdirir"));
        }
    }

    private void addFlexible(List<String> lines, DebtEntity d, LocalDate today, boolean mine) {
        if (d.getCreatedAt() == null) {
            return;
        }
        LocalDate created = d.getCreatedAt().toLocalDate();

        // Borcun yaradıldığı günün tarixində (qısa aylarda ayın son günü)
        int day = Math.min(created.getDayOfMonth(), today.lengthOfMonth());
        if (today.getDayOfMonth() != day) {
            return;
        }

        long months = ChronoUnit.MONTHS.between(YearMonth.from(created), YearMonth.from(today));
        if (months < FLEXIBLE_AFTER_MONTHS) {
            return;
        }

        String prefix = shortName(d.getDebtorName()) + ": " + money(d.getDebtAmount());
        lines.add(prefix + (mine
                ? " borcunuz " + months + " aydır ödənilməyib"
                : " borc " + months + " aydır qaytarılmır"));
    }




    private void addRecurring(List<String> lines, RecurringDebtEntity r, LocalDate today) {
        boolean mine = MY_DEBT_DESCRIPTION.equals(r.getDirection());
        String prefix = shortName(r.getDebtorName()) + ": " + money(r.getTotalAmount()) + " borcdan ";

        var now = RecurringDebtScheduleCalculator.calculate(r, today);

        // Bu gün yeni hissənin günüdür
        BigDecimal yesterdayDue = RecurringDebtScheduleCalculator
                .calculate(r, today.minusDays(1)).amountDueNow();
        if (now.amountDueNow().compareTo(yesterdayDue) > 0) {
            lines.add(prefix + money(now.amountDueNow())
                    + (mine ? " bu gün ödəməlisiniz" : " bu gün ödəməlidir"));
            return;
        }

        // Ən köhnə ödənilməmiş hissə gecikib: 5 gündən bir, maksimum 60 gün
        if (now.amountDueNow().signum() > 0 && now.nextDueDate() != null) {
            long daysLate = ChronoUnit.DAYS.between(now.nextDueDate(), today);
            if (daysLate > 0 && daysLate <= 60 && daysLate % 5 == 0) {
                lines.add(prefix + money(now.amountDueNow())
                        + (mine ? " ödənişiniz gecikir" : " ödənişi gecikdirir"));
                return;
            }
        }

        // 3 gün əvvəl
        LocalDate later = today.plusDays(3);
        if (later.getDayOfMonth() == r.getDueDay()) {
            BigDecimal upcoming = RecurringDebtScheduleCalculator.calculate(r, later)
                    .amountDueNow().subtract(now.amountDueNow());
            if (upcoming.signum() > 0) {
                lines.add(prefix + "3 gün sonra " + money(upcoming)
                        + (mine ? " ödəməlisiniz" : " ödəməlidir"));
            }
        }
    }

    private String shortName(String name) {
        if (name == null) return "Borc";
        return name.length() > 40 ? name.substring(0, 40) + "…" : name;
    }

    private String money(BigDecimal v) {
        return v.stripTrailingZeros().toPlainString() + " AZN";
    }
}

