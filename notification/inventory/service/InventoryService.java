package com.pharmacy.inventory.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.inventory.dto.DashboardStats;
import com.pharmacy.inventory.dto.MedicineView;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.repository.StockMovementRepository;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.repository.MedicineRepository;

/** Read-only questions about stock: lists, history and dashboard numbers. */
@Service
@Transactional(readOnly = true)
public class InventoryService {

    private static final int PAGE_SIZE = 20;

    private final MedicineRepository medicineRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository movementRepository;

    public InventoryService(MedicineRepository medicineRepository,
                            InventoryRepository inventoryRepository,
                            StockMovementRepository movementRepository) {
        this.medicineRepository = medicineRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
    }

    /** Medicines of this pharmacy with total stock, optionally filtered by a search word. */
    public List<MedicineView> medicinesWithStock(Long pharmacyId, String search) {
        List<Medicine> medicines = (search == null || search.isBlank())
                ? medicineRepository.findByPharmacyIdOrderByNameAsc(pharmacyId)
                : medicineRepository.search(pharmacyId, search.trim());

        Map<Long, Long> totals = totalsMap(pharmacyId);
        List<MedicineView> views = new ArrayList<>();
        for (Medicine m : medicines) {
            views.add(new MedicineView(m, totals.getOrDefault(m.getId(), 0L)));
        }
        return views;
    }

    public List<Inventory> batchesOfMedicine(Long pharmacyId, Long medicineId) {
        return inventoryRepository.findByMedicine(pharmacyId, medicineId);
    }

    /** Batches with stock, earliest expiry first. Optional search and branch filter. */
    public List<Inventory> stockedBatches(Long pharmacyId, String search, Long branchId) {
        List<Inventory> rows = (search == null || search.isBlank())
                ? inventoryRepository.findStocked(pharmacyId)
                : inventoryRepository.searchStocked(pharmacyId, search.trim());
        if (branchId == null) {
            return rows;
        }
        List<Inventory> filtered = new ArrayList<>();
        for (Inventory row : rows) {
            if (row.getBranch().getId().equals(branchId)) {
                filtered.add(row);
            }
        }
        return filtered;
    }

    public Page<StockMovement> history(Long pharmacyId, MovementType type, int page) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id"));
        return (type == null)
                ? movementRepository.findByPharmacyId(pharmacyId, pageRequest)
                : movementRepository.findByPharmacyIdAndMovementType(pharmacyId, type, pageRequest);
    }

    public DashboardStats stats(Long pharmacyId) {
        List<MedicineView> views = medicinesWithStock(pharmacyId, null);
        long active = 0, low = 0, out = 0, criticalRisk = 0;
        for (MedicineView v : views) {
            if (!v.getMedicine().isActive()) {
                continue;
            }
            active++;
            boolean isOut = "OUT".equals(v.getStatus());
            boolean isLow = "LOW".equals(v.getStatus());
            if (isOut) {
                out++;
            }
            if (isLow) {
                low++;
            }
            if (v.getMedicine().isCritical() && (isOut || isLow)) {
                criticalRisk++;
            }
        }
        LocalDate today = LocalDate.now();
        long expiringSoon = inventoryRepository.countExpiringBetween(pharmacyId, today, today.plusDays(30));
        long expired = inventoryRepository.countExpired(pharmacyId, today);
        long units = inventoryRepository.totalUnits(pharmacyId);
        return new DashboardStats(active, units, low, out, expiringSoon, expired, criticalRisk);
    }

    private Map<Long, Long> totalsMap(Long pharmacyId) {
        Map<Long, Long> totals = new HashMap<>();
        for (Object[] row : inventoryRepository.totalsByMedicine(pharmacyId)) {
            totals.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return totals;
    }
}
