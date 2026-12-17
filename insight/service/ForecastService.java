package com.pharmacy.insight.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.billing.entity.SaleItem;
import com.pharmacy.insight.repository.InsightRepository;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.repository.MedicineRepository;

/**
 * Demand Prediction (large pharmacies).
 *
 * The method is a weighted moving average, easy to explain in a viva:
 *   recent rate = units sold in the last 30 days / 30
 *   older rate  = units sold in days 31 to 90 / 60
 *   daily demand = 0.6 x recent rate + 0.4 x older rate   (recent sales count more)
 * Forecast for the next 30 days = daily demand x 30.
 * Days of cover = stock now / daily demand.
 * Suggested order = (daily demand x (30 + 7 safety days)) - stock now, never below 0.
 */
@Service
@Transactional(readOnly = true)
public class ForecastService {

    public static final int RECENT_DAYS = 30;
    public static final int HISTORY_DAYS = 90;
    public static final int HORIZON_DAYS = 30;
    public static final int SAFETY_DAYS = 7;

    /** One medicine on the Demand Prediction page. */
    public record ForecastRow(Medicine medicine, long unitsLast30, long unitsLast90, BigDecimal dailyDemand,
                              long forecast30, long stock, Long daysOfCover, String trend,
                              String risk, long suggestedOrder) { }

    private final InsightRepository insightRepository;
    private final MedicineRepository medicineRepository;
    private final InventoryRepository inventoryRepository;

    public ForecastService(InsightRepository insightRepository,
                           MedicineRepository medicineRepository,
                           InventoryRepository inventoryRepository) {
        this.insightRepository = insightRepository;
        this.medicineRepository = medicineRepository;
        this.inventoryRepository = inventoryRepository;
    }

    public List<ForecastRow> forecast(Long pharmacyId) {
        LocalDate today = LocalDate.now();
        java.time.LocalDateTime recentStart = today.minusDays(RECENT_DAYS).atStartOfDay();
        java.time.LocalDateTime historyStart = today.minusDays(HISTORY_DAYS).atStartOfDay();

        Map<Long, Long> last30 = new HashMap<>();
        Map<Long, Long> last90 = new HashMap<>();
        for (SaleItem item : insightRepository.saleItemsSince(pharmacyId, historyStart)) {
            if (item.getMedicine() == null) {
                continue;
            }
            Long id = item.getMedicine().getId();
            last90.merge(id, (long) item.getNetQuantity(), Long::sum);
            if (!item.getSale().getCreatedAt().isBefore(recentStart)) {
                last30.merge(id, (long) item.getNetQuantity(), Long::sum);
            }
        }

        Map<Long, Long> stock = new HashMap<>();
        for (Object[] row : inventoryRepository.totalsByMedicine(pharmacyId)) {
            stock.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        List<ForecastRow> rows = new ArrayList<>();
        for (Medicine m : medicineRepository.findByPharmacyIdAndActiveTrueOrderByNameAsc(pharmacyId)) {
            long u30 = last30.getOrDefault(m.getId(), 0L);
            long u90 = last90.getOrDefault(m.getId(), 0L);
            long older = u90 - u30; // days 31 to 90

            double recentRate = u30 / (double) RECENT_DAYS;
            double olderRate = older / (double) (HISTORY_DAYS - RECENT_DAYS);
            double daily = 0.6 * recentRate + 0.4 * olderRate;

            long onHand = stock.getOrDefault(m.getId(), 0L);
            long forecast = (long) Math.ceil(daily * HORIZON_DAYS);
            Long cover = (daily > 0) ? (long) Math.floor(onHand / daily) : null;
            long suggested = Math.max(0L, (long) Math.ceil(daily * (HORIZON_DAYS + SAFETY_DAYS)) - onHand);

            rows.add(new ForecastRow(m, u30, u90,
                    BigDecimal.valueOf(daily).setScale(2, RoundingMode.HALF_UP),
                    forecast, onHand, cover, trend(recentRate, olderRate), risk(daily, onHand, cover, m), suggested));
        }

        // Most urgent first: the least days of cover; medicines nobody buys go last.
        rows.sort(Comparator.comparing((ForecastRow r) -> r.daysOfCover() == null ? Long.MAX_VALUE : r.daysOfCover())
                .thenComparing(r -> r.medicine().getName()));
        return rows;
    }

    private String trend(double recentRate, double olderRate) {
        if (olderRate == 0 && recentRate == 0) {
            return "NONE";
        }
        if (olderRate == 0) {
            return "UP";
        }
        double change = (recentRate - olderRate) / olderRate;
        if (change > 0.2) {
            return "UP";
        }
        if (change < -0.2) {
            return "DOWN";
        }
        return "STEADY";
    }

    private String risk(double daily, long onHand, Long cover, Medicine m) {
        if (daily <= 0) {
            return onHand <= 0 ? "NO_DEMAND_NO_STOCK" : "NO_DEMAND";
        }
        if (onHand <= 0) {
            return "STOCKOUT";
        }
        if (cover != null && cover < 7) {
            return "CRITICAL";
        }
        if (cover != null && cover < 14) {
            return "LOW";
        }
        return m.isCritical() && cover != null && cover < 21 ? "LOW" : "OK";
    }
}
