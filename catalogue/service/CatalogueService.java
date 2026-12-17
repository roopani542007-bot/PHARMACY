package com.pharmacy.catalogue.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.catalogue.dto.CatalogueItem;
import com.pharmacy.catalogue.dto.CustomerBatchView;
import com.pharmacy.catalogue.dto.StockInfo;
import com.pharmacy.catalogue.repository.CatalogueMedicineRepository;
import com.pharmacy.catalogue.repository.EligibleStockRepository;
import com.pharmacy.catalogue.repository.PharmacySearchRepository;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.entity.MedicineBatch;
import com.pharmacy.medicine.entity.MedicineCategory;
import com.pharmacy.medicine.repository.MedicineCategoryRepository;
import com.pharmacy.pharmacy.entity.Pharmacy;

/** What a customer can see and buy from a pharmacy. */
@Service
@Transactional(readOnly = true)
public class CatalogueService {

    private final CatalogueMedicineRepository medicineRepository;
    private final EligibleStockRepository stockRepository;
    private final PharmacySearchRepository pharmacyRepository;
    private final MedicineCategoryRepository categoryRepository;

    public CatalogueService(CatalogueMedicineRepository medicineRepository,
                            EligibleStockRepository stockRepository,
                            PharmacySearchRepository pharmacyRepository,
                            MedicineCategoryRepository categoryRepository) {
        this.medicineRepository = medicineRepository;
        this.stockRepository = stockRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.categoryRepository = categoryRepository;
    }

    public List<Pharmacy> searchPharmacies(String q) {
        return pharmacyRepository.search(q == null ? "" : q.trim());
    }

    public Pharmacy getPharmacy(Long pharmacyId) {
        return pharmacyRepository.findById(pharmacyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pharmacy not found"));
    }

    public List<MedicineCategory> categories() {
        return categoryRepository.findAllByOrderByNameAsc();
    }

    public Medicine getActiveMedicine(Long pharmacyId, Long medicineId) {
        return medicineRepository.findByIdAndPharmacyIdAndActiveTrue(medicineId, pharmacyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Medicine not found"));
    }

    /** The catalogue of one pharmacy with availability and the FEFO price of each medicine. */
    public List<CatalogueItem> catalogue(Long pharmacyId, String q, Long categoryId) {
        List<Medicine> medicines = medicineRepository.findCatalogue(
                pharmacyId, q == null ? "" : q.trim(), categoryId == null ? 0L : categoryId);

        Map<Long, Long> units = new HashMap<>();
        Map<Long, BigDecimal> prices = new HashMap<>();
        // Rows come sorted by earliest expiry, so the first price seen is the FEFO price.
        for (Inventory row : stockRepository.findEligibleByPharmacy(pharmacyId, LocalDate.now())) {
            Long medicineId = row.getBatch().getMedicine().getId();
            units.merge(medicineId, (long) row.getQuantity(), Long::sum);
            prices.putIfAbsent(medicineId, row.getBatch().getSellingPrice());
        }

        List<CatalogueItem> items = new ArrayList<>();
        for (Medicine m : medicines) {
            items.add(new CatalogueItem(m, units.getOrDefault(m.getId(), 0L), prices.get(m.getId())));
        }
        return items;
    }

    /** Eligible units and FEFO price of one medicine. */
    public StockInfo stockInfo(Long pharmacyId, Long medicineId) {
        List<Inventory> rows = stockRepository.findEligibleForMedicine(pharmacyId, medicineId, LocalDate.now());
        long units = 0;
        BigDecimal price = null;
        for (Inventory row : rows) {
            units += row.getQuantity();
            if (price == null) {
                price = row.getBatch().getSellingPrice();
            }
        }
        return new StockInfo(units, price);
    }

    /** Batch information safe to show to customers (one line per batch, earliest expiry first). */
    public List<CustomerBatchView> customerBatches(Long pharmacyId, Long medicineId) {
        Map<Long, CustomerBatchView> byBatch = new LinkedHashMap<>();
        for (Inventory row : stockRepository.findEligibleForMedicine(pharmacyId, medicineId, LocalDate.now())) {
            MedicineBatch b = row.getBatch();
            byBatch.putIfAbsent(b.getId(), new CustomerBatchView(
                    b.getBatchNumber(), b.getManufactureDate(), b.getExpiryDate(), b.getSellingPrice()));
        }
        return new ArrayList<>(byBatch.values());
    }
}
