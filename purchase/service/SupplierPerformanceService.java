package com.pharmacy.purchase.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.purchase.dto.SupplierSummary;
import com.pharmacy.purchase.entity.SupplierPerformance;
import com.pharmacy.purchase.repository.SupplierPerformanceRepository;
import com.pharmacy.supplier.entity.Supplier;
import com.pharmacy.supplier.repository.SupplierRepository;

/**
 * Feature 5: supplier reliability summary.
 * Score = 40% on-time deliveries + 40% fill rate (received / ordered) + 20% undamaged goods.
 * It uses only the real receiving records of YOUR pharmacy. No AI model is involved.
 */
@Service
public class SupplierPerformanceService {

    private final SupplierRepository supplierRepository;
    private final SupplierPerformanceRepository performanceRepository;

    public SupplierPerformanceService(SupplierRepository supplierRepository,
                                      SupplierPerformanceRepository performanceRepository) {
        this.supplierRepository = supplierRepository;
        this.performanceRepository = performanceRepository;
    }

    @Transactional(readOnly = true)
    public List<SupplierSummary> summaries(Long pharmacyId) {
        Map<Long, List<SupplierPerformance>> bySupplier = new HashMap<>();
        for (SupplierPerformance p : performanceRepository.findByPharmacyId(pharmacyId)) {
            bySupplier.computeIfAbsent(p.getSupplier().getId(), k -> new ArrayList<>()).add(p);
        }
        List<SupplierSummary> result = new ArrayList<>();
        for (Supplier s : supplierRepository.findAllByOrderByCompanyNameAsc()) {
            result.add(summarize(s, bySupplier.getOrDefault(s.getId(), new ArrayList<>())));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public SupplierSummary summaryFor(Long pharmacyId, Supplier supplier) {
        List<SupplierPerformance> rows = new ArrayList<>();
        for (SupplierPerformance p : performanceRepository.findByPharmacyId(pharmacyId)) {
            if (p.getSupplier().getId().equals(supplier.getId())) {
                rows.add(p);
            }
        }
        return summarize(supplier, rows);
    }

    private SupplierSummary summarize(Supplier supplier, List<SupplierPerformance> rows) {
        int orders = rows.size();
        if (orders == 0) {
            return new SupplierSummary(supplier, 0, 0, 0, 0, 0, 0, 0, 0, "No history yet", "-");
        }
        long onTime = 0, lateOrders = 0, ordered = 0, received = 0, shortUnits = 0, damaged = 0;
        for (SupplierPerformance p : rows) {
            if (p.getDaysLate() == 0) {
                onTime++;
            } else {
                lateOrders++;
            }
            ordered += p.getOrderedQuantity();
            received += p.getReceivedQuantity();
            shortUnits += p.getShortQuantity();
            damaged += p.getDamagedQuantity();
        }
        double onTimeRate = (double) onTime / orders;
        double fillRate = ordered > 0 ? Math.min(1.0, (double) received / ordered) : 0;
        double damageRate = received > 0 ? Math.min(1.0, (double) damaged / received) : 0;
        int score = (int) Math.round(100 * (0.4 * onTimeRate + 0.4 * fillRate + 0.2 * (1 - damageRate)));

        String rating = score >= 85 ? "Reliable" : (score >= 65 ? "Acceptable" : "Needs attention");
        String confidence = orders < 3 ? "Low (fewer than 3 received orders)"
                : (orders < 10 ? "Medium" : "High");
        return new SupplierSummary(supplier, orders, Math.round(onTimeRate * 100), Math.round(fillRate * 100),
                Math.round(damageRate * 100), shortUnits, damaged, lateOrders, score, rating, confidence);
    }
}
