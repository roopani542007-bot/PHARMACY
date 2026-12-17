package com.pharmacy.inventory.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.inventory.dto.StockEntryCheck;
import com.pharmacy.inventory.dto.StockEntryForm;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.repository.StockMovementRepository;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.entity.MedicineBatch;
import com.pharmacy.medicine.repository.MedicineBatchRepository;
import com.pharmacy.medicine.repository.MedicineRepository;
import com.pharmacy.pharmacy.entity.PharmacyBranch;
import com.pharmacy.pharmacy.repository.PharmacyBranchRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/** Adds stock to the inventory and writes the stock-history line (Features 3 and 14). */
@Service
public class StockEntryService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.pharmacy.audit.service.AuditService auditService;

    private static final int NEAR_EXPIRY_DAYS = 90;
    private static final int MAX_SHELF_LIFE_MONTHS = 60;
    private static final int LARGE_QUANTITY = 50000;

    private final MedicineRepository medicineRepository;
    private final MedicineBatchRepository batchRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository movementRepository;
    private final PharmacyBranchRepository branchRepository;
    private final PharmacyRepository pharmacyRepository;
    private final UserRepository userRepository;

    public StockEntryService(MedicineRepository medicineRepository,
                             MedicineBatchRepository batchRepository,
                             InventoryRepository inventoryRepository,
                             StockMovementRepository movementRepository,
                             PharmacyBranchRepository branchRepository,
                             PharmacyRepository pharmacyRepository,
                             UserRepository userRepository) {
        this.medicineRepository = medicineRepository;
        this.batchRepository = batchRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.branchRepository = branchRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.userRepository = userRepository;
    }

    public static String normalizeBatchNumber(String batchNumber) {
        return batchNumber.trim().toUpperCase();
    }

    /**
     * Feature 14: look for mistakes BEFORE saving.
     * Call this only after the basic form validation passed (all fields filled).
     */
    public StockEntryCheck check(Long pharmacyId, StockEntryForm f) {
        StockEntryCheck check = new StockEntryCheck();
        LocalDate today = LocalDate.now();

        // 1. The medicine and branch must belong to THIS pharmacy
        Optional<Medicine> medicine = medicineRepository.findByIdAndPharmacyId(f.getMedicineId(), pharmacyId);
        if (medicine.isEmpty() || !medicine.get().isActive()) {
            check.addError("medicineId", "Choose an active medicine from your own catalogue");
        }
        if (branchRepository.findByIdAndPharmacyId(f.getBranchId(), pharmacyId).isEmpty()) {
            check.addError("branchId", "Choose one of your own branches");
        }

        // 2. Dates
        if (f.getManufactureDate().isAfter(today)) {
            check.addError("manufactureDate", "Manufacturing date cannot be in the future");
        }
        if (!f.getExpiryDate().isAfter(f.getManufactureDate())) {
            check.addError("expiryDate", "Expiry date must be after the manufacturing date");
        } else if (f.getExpiryDate().isBefore(today)) {
            check.addError("expiryDate", "This batch has already expired and cannot be added to stock");
        } else {
            long daysLeft = ChronoUnit.DAYS.between(today, f.getExpiryDate());
            if (daysLeft <= NEAR_EXPIRY_DAYS) {
                check.addWarning("This batch expires in only " + daysLeft + " days.");
            }
            long shelfMonths = ChronoUnit.MONTHS.between(f.getManufactureDate(), f.getExpiryDate());
            if (shelfMonths > MAX_SHELF_LIFE_MONTHS) {
                check.addWarning("The shelf life is " + shelfMonths
                        + " months, which is unusually long. Please check both dates.");
            }
        }

        // 3. Batch consistency: the same batch number must always have the same dates
        if (medicine.isPresent()) {
            String batchNo = normalizeBatchNumber(f.getBatchNumber());
            Optional<MedicineBatch> existing = batchRepository
                    .findByMedicineIdAndBatchNumber(medicine.get().getId(), batchNo);
            if (existing.isPresent()) {
                MedicineBatch b = existing.get();
                boolean sameDates = b.getExpiryDate().equals(f.getExpiryDate())
                        && b.getManufactureDate().equals(f.getManufactureDate());
                if (!sameDates) {
                    check.addError("batchNumber", "Batch " + batchNo + " already exists for this medicine with "
                            + "manufacturing date " + b.getManufactureDate() + " and expiry date "
                            + b.getExpiryDate() + ". The same batch number must have the same dates. "
                            + "Check the batch number or the dates.");
                } else if (b.getPurchasePrice().compareTo(f.getPurchasePrice()) != 0
                        || b.getSellingPrice().compareTo(f.getSellingPrice()) != 0) {
                    check.addWarning("Batch " + batchNo + " already exists with purchase price "
                            + b.getPurchasePrice() + " and selling price " + b.getSellingPrice()
                            + ". The existing prices will be kept.");
                }
            }
        }

        // 4. Prices and quantity
        if (f.getSellingPrice().compareTo(f.getPurchasePrice()) < 0) {
            check.addWarning("The selling price is lower than the purchase price.");
        }
        if (f.getQuantity() > LARGE_QUANTITY) {
            check.addWarning("The quantity " + f.getQuantity() + " is unusually large. Please check it.");
        }
        return check;
    }

    /**
     * Saves the stock. Batch, inventory and history line are saved together:
     * if one step fails, nothing is saved (@Transactional).
     */
    @Transactional
    public Inventory addStock(User user, StockEntryForm f) {
        Long pharmacyId = user.getPharmacy().getId();

        // Never trust ids sent by the browser: load them through the pharmacy filter.
        Medicine medicine = medicineRepository.findByIdAndPharmacyId(f.getMedicineId(), pharmacyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Medicine not found"));
        PharmacyBranch branch = branchRepository.findByIdAndPharmacyId(f.getBranchId(), pharmacyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));

        String batchNo = normalizeBatchNumber(f.getBatchNumber());

        MedicineBatch batch = batchRepository.findByMedicineIdAndBatchNumber(medicine.getId(), batchNo)
                .orElseGet(() -> {
                    MedicineBatch b = new MedicineBatch();
                    b.setMedicine(medicine);
                    b.setBatchNumber(batchNo);
                    b.setManufactureDate(f.getManufactureDate());
                    b.setExpiryDate(f.getExpiryDate());
                    b.setPurchasePrice(f.getPurchasePrice());
                    b.setSellingPrice(f.getSellingPrice());
                    return batchRepository.save(b);
                });

        Inventory inventory = inventoryRepository.findByBranchIdAndBatchId(branch.getId(), batch.getId())
                .orElseGet(() -> {
                    Inventory i = new Inventory();
                    i.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
                    i.setBranch(branch);
                    i.setBatch(batch);
                    i.setQuantity(0);
                    return i;
                });
        inventory.setQuantity(inventory.getQuantity() + f.getQuantity());
        inventory = inventoryRepository.save(inventory);

        StockMovement movement = new StockMovement();
        movement.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        movement.setBranch(branch);
        movement.setBatch(batch);
        movement.setMovementType(MovementType.STOCK_IN);
        movement.setQuantityChange(f.getQuantity());
        movement.setQuantityAfter(inventory.getQuantity());
        movement.setPerformedBy(userRepository.getReferenceById(user.getId()));
        String note = (f.getNote() == null) ? "" : f.getNote().trim();
        movement.setReason(note.isEmpty() ? "Stock added" : "Stock added: " + note);
        movementRepository.save(movement);

        auditService.log(user, pharmacyId, "STOCK_IN", "Inventory", inventory.getId(),
                "Added " + f.getQuantity() + " units of " + medicine.getDisplayName()
                        + ", batch " + batchNo + ", expiry " + f.getExpiryDate()
                        + ". Stock in this branch is now " + inventory.getQuantity() + ".");
        return inventory;
    }
}
