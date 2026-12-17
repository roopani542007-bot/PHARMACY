package com.pharmacy.pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.audit.service.AuditService;
import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.entity.SaleItem;
import com.pharmacy.billing.entity.SaleType;
import com.pharmacy.billing.repository.SaleItemRepository;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.repository.StockMovementRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;
import com.pharmacy.pos.entity.SaleReturn;
import com.pharmacy.pos.entity.SaleReturnItem;
import com.pharmacy.pos.repository.SaleReturnItemRepository;
import com.pharmacy.pos.repository.SaleReturnRepository;

/**
 * Returns on walk-in bills: refund, and put sealed unexpired stock back on the shelf (same batch).
 * Damaged items are refunded but NOT added back to stock.
 */
@Service
public class SaleReturnService {

    public static final int RETURN_WINDOW_DAYS = 7;
    public static final Set<String> REASONS = Set.of("WRONG_ITEM", "BILLING_ERROR", "EXCESS_QUANTITY",
            "DAMAGED_PACK", "CHANGED_MIND");
    public static final Set<String> CONDITIONS = Set.of("SEALED", "DAMAGED");

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SaleReturnRepository returnRepository;
    private final SaleReturnItemRepository returnItemRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository movementRepository;
    private final PharmacyRepository pharmacyRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public SaleReturnService(SaleRepository saleRepository, SaleItemRepository saleItemRepository,
                             SaleReturnRepository returnRepository, SaleReturnItemRepository returnItemRepository,
                             InventoryRepository inventoryRepository, StockMovementRepository movementRepository,
                             PharmacyRepository pharmacyRepository, UserRepository userRepository,
                             AuditService auditService) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.returnRepository = returnRepository;
        this.returnItemRepository = returnItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    /** True while the bill can still take returns (walk-in, inside the window, something left to return). */
    public boolean canReturn(Sale sale, List<SaleItem> lines) {
        return sale.isWalkIn()
                && sale.getCreatedAt() != null
                && !sale.getCreatedAt().plusDays(RETURN_WINDOW_DAYS).isBefore(LocalDateTime.now())
                && lines.stream().anyMatch(l -> l.getNetQuantity() > 0);
    }

    @Transactional(readOnly = true)
    public List<SaleReturn> returnsOf(Long saleId) {
        return returnRepository.findBySaleIdOrderByIdDesc(saleId);
    }

    @Transactional(readOnly = true)
    public List<SaleReturnItem> returnItemsOf(Long saleId) {
        return returnItemRepository.findBySaleReturnSaleIdOrderByIdAsc(saleId);
    }

    /** @param quantities sale-item id -> units to return (0 or missing = keep) */
    @Transactional
    public SaleReturn processReturn(User pharmacist, Long saleId, Map<Long, Integer> quantities,
                                    String reason, String condition, String note) {
        Long pharmacyId = pharmacist.getPharmacy().getId();
        Sale sale = saleRepository.findForUpdate(saleId, pharmacyId)
                .orElseThrow(() -> new BusinessException("Bill not found."));
        if (sale.getSaleType() != SaleType.WALK_IN) {
            throw new BusinessException("Returns here are only for counter (walk-in) bills.");
        }
        if (sale.getCreatedAt().plusDays(RETURN_WINDOW_DAYS).isBefore(LocalDateTime.now())) {
            throw new BusinessException("This bill is older than " + RETURN_WINDOW_DAYS + " days and cannot take returns.");
        }
        String why = reason == null ? "" : reason.trim().toUpperCase();
        String cond = condition == null ? "" : condition.trim().toUpperCase();
        if (!REASONS.contains(why)) {
            throw new BusinessException("Choose the reason for the return.");
        }
        if (!CONDITIONS.contains(cond)) {
            throw new BusinessException("Choose the condition of the returned items.");
        }

        List<SaleItem> lines = saleItemRepository.findBySaleIdOrderByIdAsc(saleId);
        BigDecimal subtotal = sale.getSubtotal() != null ? sale.getSubtotal() : sale.getTotalAmount();
        BigDecimal ratio = subtotal.signum() == 0 ? BigDecimal.ONE
                : sale.getTotalAmount().divide(subtotal, 10, RoundingMode.HALF_UP);   // spreads the bill discount over lines
        BigDecimal refundable = sale.getTotalAmount().subtract(sale.getRefundTotal());

        SaleReturn ret = new SaleReturn();
        ret.setSale(sale);
        ret.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        ret.setReason(why);
        ret.setItemCondition(cond);
        ret.setNote(PosService.clean(note, 500));
        ret.setRefundAmount(BigDecimal.ZERO);
        ret.setCreatedBy(userRepository.getReferenceById(pharmacist.getId()));
        ret = returnRepository.save(ret);

        BigDecimal refundTotal = BigDecimal.ZERO;
        int units = 0;
        LocalDate today = LocalDate.now();
        for (SaleItem line : lines) {
            int qty = quantities.getOrDefault(line.getId(), 0);
            if (qty <= 0) {
                continue;
            }
            if (qty > line.getNetQuantity()) {
                throw new BusinessException("You can return at most " + line.getNetQuantity() + " of "
                        + line.getMedicineName() + " (batch " + line.getBatchNumber() + ").");
            }
            if ("CHANGED_MIND".equals(why) && line.getMedicine().isRequiresPrescription()) {
                throw new BusinessException(line.getMedicineName()
                        + " is a prescription-only medicine and cannot be returned because the customer changed their mind.");
            }

            BigDecimal refund = line.getUnitPrice().multiply(BigDecimal.valueOf(qty))
                    .multiply(ratio).setScale(2, RoundingMode.HALF_UP);
            refund = refund.min(refundable.subtract(refundTotal));      // never refund more than was paid
            boolean restock = "SEALED".equals(cond) && line.getExpiryDate().isAfter(today);

            if (restock) {
                Inventory inv = inventoryRepository.findByBranchIdAndBatchId(line.getBranch().getId(), line.getBatch().getId())
                        .orElseGet(() -> {
                            Inventory fresh = new Inventory();
                            fresh.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
                            fresh.setBranch(line.getBranch());
                            fresh.setBatch(line.getBatch());
                            fresh.setQuantity(0);
                            return fresh;
                        });
                inv.setQuantity(inv.getQuantity() + qty);
                inv = inventoryRepository.save(inv);

                StockMovement movement = new StockMovement();
                movement.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
                movement.setBranch(line.getBranch());
                movement.setBatch(line.getBatch());
                movement.setMovementType(MovementType.RETURN);
                movement.setQuantityChange(qty);
                movement.setQuantityAfter(inv.getQuantity());
                movement.setReason("Return on " + sale.getBillNumber());
                movement.setPerformedBy(userRepository.getReferenceById(pharmacist.getId()));
                movementRepository.save(movement);
            }

            line.setReturnedQuantity(line.getReturnedQuantity() + qty);
            saleItemRepository.save(line);

            SaleReturnItem item = new SaleReturnItem();
            item.setSaleReturn(ret);
            item.setSaleItem(line);
            item.setQuantity(qty);
            item.setRefundAmount(refund);
            item.setRestocked(restock);
            returnItemRepository.save(item);

            refundTotal = refundTotal.add(refund);
            units += qty;
        }
        if (units == 0) {
            throw new BusinessException("Enter the quantity to return for at least one medicine.");
        }

        ret.setRefundAmount(refundTotal);
        returnRepository.save(ret);
        sale.setRefundTotal(sale.getRefundTotal().add(refundTotal));
        saleRepository.save(sale);

        auditService.log(pharmacist, pharmacyId, "POS_RETURN", "Sale", sale.getId(),
                sale.getBillNumber() + ": " + units + " unit(s) returned (" + why + ", " + cond + "), refund Rs. " + refundTotal);
        return ret;
    }
}
