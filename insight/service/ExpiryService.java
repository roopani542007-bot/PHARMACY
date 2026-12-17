package com.pharmacy.insight.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.audit.service.AuditService;
import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.repository.StockMovementRepository;
import com.pharmacy.notification.service.NotificationService;

/**
 * Expiry Management: shows which batches are expired or close to expiry and lets staff
 * write expired stock off the shelves. A write-off is a stock movement plus an audit line,
 * so nothing disappears without a trace.
 */
@Service
public class ExpiryService {

    /** One batch on the Expiry Management page. */
    public record ExpiryRow(Inventory inventory, long daysLeft, String bucket, BigDecimal costValue) { }

    /** The whole page: the rows of each bucket and the money at risk. */
    public record ExpiryOverview(List<ExpiryRow> expired, List<ExpiryRow> within30,
                                 List<ExpiryRow> within60, List<ExpiryRow> within90,
                                 BigDecimal expiredValue, BigDecimal within30Value, long expiredUnits) { }

    public static final String WRITE_OFF_REASON = "Expired write-off";

    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository movementRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public ExpiryService(InventoryRepository inventoryRepository,
                         StockMovementRepository movementRepository,
                         UserRepository userRepository,
                         AuditService auditService,
                         NotificationService notificationService) {
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public ExpiryOverview overview(Long pharmacyId) {
        LocalDate today = LocalDate.now();
        List<ExpiryRow> expired = new ArrayList<>();
        List<ExpiryRow> d30 = new ArrayList<>();
        List<ExpiryRow> d60 = new ArrayList<>();
        List<ExpiryRow> d90 = new ArrayList<>();
        BigDecimal expiredValue = BigDecimal.ZERO;
        BigDecimal d30Value = BigDecimal.ZERO;
        long expiredUnits = 0;

        // findStocked is already sorted: earliest expiry first
        for (Inventory inv : inventoryRepository.findStocked(pharmacyId)) {
            long days = ChronoUnit.DAYS.between(today, inv.getBatch().getExpiryDate());
            if (days > 90) {
                break; // sorted by expiry, so everything after this is later
            }
            BigDecimal value = inv.getBatch().getPurchasePrice().multiply(BigDecimal.valueOf(inv.getQuantity()));
            if (days < 0) {
                expired.add(new ExpiryRow(inv, days, "EXPIRED", value));
                expiredValue = expiredValue.add(value);
                expiredUnits += inv.getQuantity();
            } else if (days <= 30) {
                d30.add(new ExpiryRow(inv, days, "30", value));
                d30Value = d30Value.add(value);
            } else if (days <= 60) {
                d60.add(new ExpiryRow(inv, days, "60", value));
            } else {
                d90.add(new ExpiryRow(inv, days, "90", value));
            }
        }
        return new ExpiryOverview(expired, d30, d60, d90, expiredValue, d30Value, expiredUnits);
    }

    /** Writes one expired batch off. Returns the number of units removed. */
    @Transactional
    public int writeOff(User actor, Long inventoryId) {
        Inventory inv = inventoryRepository.findById(inventoryId)
                .orElseThrow(() -> new BusinessException("That batch was not found."));
        if (!inv.getPharmacy().getId().equals(actor.getPharmacy().getId())) {
            throw new BusinessException("That batch does not belong to your pharmacy.");
        }
        int removed = doWriteOff(actor, inv);
        notificationService.notifyRole(actor.getPharmacy().getId(), "OWNER", "Expired stock written off",
                removed + " units of " + inv.getBatch().getMedicine().getName() + " (batch "
                        + inv.getBatch().getBatchNumber() + ") were written off by " + actor.getFullName() + ".",
                "/owner/inventory-reports");
        return removed;
    }

    /** Writes off every expired batch of the pharmacy. Returns the number of batches handled. */
    @Transactional
    public int writeOffAllExpired(User actor) {
        Long pharmacyId = actor.getPharmacy().getId();
        int batches = 0;
        int units = 0;
        for (Inventory inv : inventoryRepository.findStocked(pharmacyId)) {
            if (inv.getBatch().getExpiryDate().isBefore(LocalDate.now())) {
                units += doWriteOff(actor, inv);
                batches++;
            }
        }
        if (batches == 0) {
            throw new BusinessException("There is no expired stock to write off.");
        }
        notificationService.notifyRole(pharmacyId, "OWNER", "Expired stock written off",
                batches + " expired batches (" + units + " units) were written off by " + actor.getFullName() + ".",
                "/owner/inventory-reports");
        return batches;
    }

    private int doWriteOff(User actor, Inventory inv) {
        if (!inv.getBatch().getExpiryDate().isBefore(LocalDate.now())) {
            throw new BusinessException("Only expired batches can be written off. "
                    + inv.getBatch().getBatchNumber() + " has not expired yet.");
        }
        int removed = inv.getQuantity();
        if (removed <= 0) {
            throw new BusinessException("There is no stock left in that batch.");
        }
        inv.setQuantity(0);
        inventoryRepository.save(inv);

        StockMovement movement = new StockMovement();
        movement.setPharmacy(inv.getPharmacy());
        movement.setBranch(inv.getBranch());
        movement.setBatch(inv.getBatch());
        movement.setMovementType(MovementType.ADJUSTMENT);
        movement.setQuantityChange(-removed);
        movement.setQuantityAfter(0);
        movement.setReason(WRITE_OFF_REASON + ": batch " + inv.getBatch().getBatchNumber()
                + " expired on " + inv.getBatch().getExpiryDate());
        movement.setPerformedBy(userRepository.getReferenceById(actor.getId()));
        movementRepository.save(movement);

        auditService.log(actor, inv.getPharmacy().getId(), "EXPIRED_WRITE_OFF", "Inventory", inv.getId(),
                "Wrote off " + removed + " units of " + inv.getBatch().getMedicine().getName()
                        + " batch " + inv.getBatch().getBatchNumber() + " (expired "
                        + inv.getBatch().getExpiryDate() + ").");
        return removed;
    }
}
