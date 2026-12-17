package com.pharmacy.pos.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.billing.entity.SaleType;
import com.pharmacy.billing.repository.SaleRepository;

/** Numbers for the counter-sales summary (pharmacist dashboard, sales page, owner page). */
@Service
public class WalkInReportService {

    public record Summary(long bills, BigDecimal billed, BigDecimal refunds, BigDecimal net) { }

    public record Line(String label, long bills, BigDecimal amount) { }

    public record Report(Summary summary, List<Line> byPayment, List<Line> byCashier) { }

    private final SaleRepository saleRepository;

    public WalkInReportService(SaleRepository saleRepository) {
        this.saleRepository = saleRepository;
    }

    @Transactional(readOnly = true)
    public Summary today(Long pharmacyId) {
        LocalDate today = LocalDate.now();
        return summary(pharmacyId, today.atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    @Transactional(readOnly = true)
    public Report lastDays(Long pharmacyId, int days) {
        LocalDateTime from = LocalDate.now().minusDays(Math.max(days, 1) - 1L).atStartOfDay();
        LocalDateTime to = LocalDate.now().plusDays(1).atStartOfDay();
        return new Report(summary(pharmacyId, from, to),
                lines(saleRepository.byPaymentMethod(pharmacyId, SaleType.WALK_IN, from, to)),
                lines(saleRepository.byCashier(pharmacyId, SaleType.WALK_IN, from, to)));
    }

    private Summary summary(Long pharmacyId, LocalDateTime from, LocalDateTime to) {
        List<Object[]> rows = saleRepository.totals(pharmacyId, SaleType.WALK_IN, from, to);
        Object[] r = rows.isEmpty() ? new Object[] {0L, BigDecimal.ZERO, BigDecimal.ZERO} : rows.get(0);
        BigDecimal billed = (BigDecimal) r[1];
        BigDecimal refunds = (BigDecimal) r[2];
        return new Summary(((Number) r[0]).longValue(), billed, refunds, billed.subtract(refunds));
    }

    private List<Line> lines(List<Object[]> rows) {
        List<Line> out = new ArrayList<>();
        for (Object[] r : rows) {
            out.add(new Line(r[0] == null ? "-" : r[0].toString(), ((Number) r[1]).longValue(), (BigDecimal) r[2]));
        }
        return out;
    }
}
