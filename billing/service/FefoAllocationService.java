package com.pharmacy.billing.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.catalogue.repository.EligibleStockRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.inventory.entity.Inventory;

/**
 * Feature 7: FEFO = First Expiry, First Out.
 * Takes stock from the batch that expires FIRST and never from expired batches.
 * If one batch is not enough, the next-earliest batch is used as well.
 */
@Service
public class FefoAllocationService {

    /** "Take this many units from this inventory row." */
    public record Allocation(Inventory inventory, int quantity) { }

    private final EligibleStockRepository stockRepository;

    public FefoAllocationService(EligibleStockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    /** Must run inside a transaction: the rows are locked until the transaction ends. */
    @Transactional
    public List<Allocation> allocate(Long pharmacyId, Long medicineId, String medicineLabel, int quantity) {
        List<Inventory> rows = stockRepository.findEligibleForUpdate(pharmacyId, medicineId, LocalDate.now());

        int remaining = quantity;
        List<Allocation> result = new ArrayList<>();
        for (Inventory row : rows) {
            if (remaining <= 0) {
                break;
            }
            int take = Math.min(row.getQuantity(), remaining);
            result.add(new Allocation(row, take));
            remaining -= take;
        }
        if (remaining > 0) {
            throw new BusinessException("Not enough non-expired stock for " + medicineLabel
                    + ". Needed " + quantity + ", available " + (quantity - remaining) + ".");
        }
        return result;
    }
}
