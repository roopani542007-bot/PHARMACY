package com.pharmacy.purchase.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.inventory.dto.StockEntryCheck;
import com.pharmacy.inventory.dto.StockEntryForm;
import com.pharmacy.inventory.service.StockEntryService;
import com.pharmacy.pharmacy.repository.PharmacyBranchRepository;
import com.pharmacy.purchase.dto.ReceiveCheck;
import com.pharmacy.purchase.dto.ReceiveLine;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.entity.PurchaseOrderItem;
import com.pharmacy.purchase.entity.PurchaseStatus;
import com.pharmacy.purchase.entity.SupplierPerformance;
import com.pharmacy.purchase.repository.PurchaseOrderItemRepository;
import com.pharmacy.purchase.repository.PurchaseOrderRepository;
import com.pharmacy.purchase.repository.SupplierPerformanceRepository;
import com.pharmacy.supplier.entity.SupplierProduct;
import com.pharmacy.supplier.repository.SupplierProductRepository;

/**
 * "Pharmacy verifies received stock": the pharmacist checks what really arrived, damaged goods are
 * kept out of stock, good goods go into the inventory (with the Phase 5 stock-entry checks),
 * and the supplier's performance line is written (Feature 5).
 */
@Service
public class ReceivingService {

    private static final Pattern BATCH = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9\\-/]{1,29}$");
    private static final int MAX_QUANTITY = 1000000;
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private final PurchaseOrderRepository orderRepository;
    private final PurchaseOrderItemRepository itemRepository;
    private final PharmacyBranchRepository branchRepository;
    private final StockEntryService stockEntryService;
    private final SupplierPerformanceRepository performanceRepository;
    private final SupplierProductRepository supplierProductRepository;

    public ReceivingService(PurchaseOrderRepository orderRepository,
                            PurchaseOrderItemRepository itemRepository,
                            PharmacyBranchRepository branchRepository,
                            StockEntryService stockEntryService,
                            SupplierPerformanceRepository performanceRepository,
                            SupplierProductRepository supplierProductRepository) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.branchRepository = branchRepository;
        this.stockEntryService = stockEntryService;
        this.performanceRepository = performanceRepository;
        this.supplierProductRepository = supplierProductRepository;
    }

    /** One checked row of the delivery. */
    private static class Prepared {
        PurchaseOrderItem item;
        int received;
        int damaged;
        StockEntryForm form; // null when nothing goes into stock
    }

    private static class Evaluation {
        final ReceiveCheck check = new ReceiveCheck();
        final List<Prepared> rows = new ArrayList<>();
        PurchaseOrder po;
    }

    @Transactional(readOnly = true)
    public ReceiveCheck check(User staff, Long poId, Long branchId, List<ReceiveLine> lines) {
        return evaluate(staff, poId, branchId, lines).check;
    }

    @Transactional
    public void receive(User staff, Long poId, Long branchId, List<ReceiveLine> lines) {
        Evaluation ev = evaluate(staff, poId, branchId, lines);
        if (ev.check.hasErrors()) {
            throw new BusinessException(ev.check.getErrors().get(0));
        }

        int ordered = 0;
        int receivedTotal = 0;
        int shortTotal = 0;
        int damagedTotal = 0;
        for (Prepared row : ev.rows) {
            if (row.form != null) {
                stockEntryService.addStock(staff, row.form); // inventory + stock history line
            }
            row.item.setQuantityReceived(row.received);
            row.item.setQuantityDamaged(row.damaged);
            itemRepository.save(row.item);
            reduceSupplierStock(ev.po, row.item, row.received);

            ordered += row.item.getQuantityRequested();
            receivedTotal += row.received;
            shortTotal += Math.max(0, row.item.getQuantityRequested() - row.received);
            damagedTotal += row.damaged;
        }

        PurchaseOrder po = ev.po;
        LocalDate today = LocalDate.now();
        po.setStatus(PurchaseStatus.RECEIVED);
        po.setReceivedAt(LocalDateTime.now());
        orderRepository.save(po);

        SupplierPerformance perf = new SupplierPerformance();
        perf.setSupplier(po.getSupplier());
        perf.setPharmacy(po.getPharmacy());
        perf.setPurchaseOrder(po);
        perf.setExpectedDate(po.getExpectedDeliveryDate());
        perf.setActualDate(today);
        long late = po.getExpectedDeliveryDate() == null ? 0
                : Math.max(0, ChronoUnit.DAYS.between(po.getExpectedDeliveryDate(), today));
        perf.setDaysLate((int) late);
        perf.setOrderedQuantity(ordered);
        perf.setReceivedQuantity(receivedTotal);
        perf.setShortQuantity(shortTotal);
        perf.setDamagedQuantity(damagedTotal);
        performanceRepository.save(perf);
    }

    /** The goods left the supplier: take the delivered quantity off the supplier's available count. */
    private void reduceSupplierStock(PurchaseOrder po, PurchaseOrderItem item, int delivered) {
        if (delivered <= 0) {
            return;
        }
        SupplierProduct p = item.getSupplierProduct() != null ? item.getSupplierProduct()
                : supplierProductRepository.findMatch(po.getSupplier().getId(), item.getMedicineName()).orElse(null);
        if (p == null) {
            return;
        }
        int left = Math.max(0, p.getAvailableQuantity() - delivered);
        p.setAvailableQuantity(left);
        if (left == 0) {
            p.setAvailable(false);
        }
        supplierProductRepository.save(p);
    }

    // ------------------------------------------------------------------

    private Evaluation evaluate(User staff, Long poId, Long branchId, List<ReceiveLine> lines) {
        Evaluation ev = new Evaluation();
        Long pharmacyId = staff.getPharmacy().getId();

        ev.po = orderRepository.findByIdAndPharmacyId(poId, pharmacyId).orElse(null);
        if (ev.po == null) {
            ev.check.error("Purchase order not found.");
            return ev;
        }
        if (ev.po.getStatus() != PurchaseStatus.CONFIRMED && ev.po.getStatus() != PurchaseStatus.DISPATCHED) {
            ev.check.error("Stock can be received only for a confirmed or dispatched purchase order (current status: "
                    + ev.po.getStatus().getLabel() + ").");
            return ev;
        }
        if (branchId == null || branchRepository.findByIdAndPharmacyId(branchId, pharmacyId).isEmpty()) {
            ev.check.error("Please choose the branch that receives the stock.");
            return ev;
        }

        Map<Long, ReceiveLine> byItem = new HashMap<>();
        for (ReceiveLine l : lines) {
            byItem.put(l.getItemId(), l);
        }

        boolean anyReceived = false;
        for (PurchaseOrderItem item : itemRepository.findByPurchaseOrderIdOrderByIdAsc(ev.po.getId())) {
            Prepared row = new Prepared();
            row.item = item;
            ReceiveLine line = byItem.get(item.getId());
            String name = item.getMedicineName();

            Integer received = parseCount(line == null ? null : line.getReceived(), name, "Received quantity", ev.check);
            Integer damaged = parseCount(line == null ? null : line.getDamaged(), name, "Damaged quantity", ev.check);
            if (received == null || damaged == null) {
                ev.rows.add(row);
                continue;
            }
            if (damaged > received) {
                ev.check.error(name + ": damaged quantity cannot be more than the received quantity.");
                ev.rows.add(row);
                continue;
            }
            row.received = received;
            row.damaged = damaged;
            if (received > 0) {
                anyReceived = true;
            }
            if (received > item.getQuantityRequested()) {
                ev.check.warning(name + ": received " + received + " but only " + item.getQuantityRequested()
                        + " were ordered.");
            }
            if (received < item.getQuantityRequested()) {
                ev.check.warning(name + ": short delivery. Ordered " + item.getQuantityRequested()
                        + ", received " + received + ". This is recorded against the supplier.");
            }
            if (damaged > 0) {
                ev.check.warning(name + ": " + damaged + " damaged units will be kept out of stock "
                        + "and recorded against the supplier.");
            }

            int accepted = received - damaged;
            if (accepted > 0) {
                row.form = buildStockForm(ev, row, line, branchId, accepted);
            }
            ev.rows.add(row);
        }
        if (!anyReceived && !ev.check.hasErrors()) {
            ev.check.error("Enter the received quantity of at least one medicine.");
        }
        return ev;
    }

    /** Checks batch, dates and prices of one accepted row and runs the Phase 5 stock-entry checks. */
    private StockEntryForm buildStockForm(Evaluation ev, Prepared row, ReceiveLine line, Long branchId, int accepted) {
        String name = row.item.getMedicineName();
        ReceiveCheck check = ev.check;
        if (line == null) {
            check.error(name + ": batch details are missing.");
            return null;
        }
        String batch = line.getBatch() == null ? "" : line.getBatch().trim();
        if (!BATCH.matcher(batch).matches()) {
            check.error(name + ": batch number must be 2 to 30 characters (letters, digits, - or /).");
        }
        LocalDate mfg = parseDate(line.getManufactureDate());
        LocalDate exp = parseDate(line.getExpiryDate());
        if (mfg == null) {
            check.error(name + ": enter a valid manufacturing date.");
        }
        if (exp == null) {
            check.error(name + ": enter a valid expiry date.");
        }
        BigDecimal sell = parsePrice(line.getSellingPrice());
        if (sell == null) {
            check.error(name + ": enter a valid selling price (more than 0, up to 2 decimals).");
        }
        BigDecimal buy = row.item.getQuotedUnitPrice();
        if (buy == null) {
            check.error(name + ": this item has no quoted price.");
        }
        if (mfg == null || exp == null || sell == null || buy == null || !BATCH.matcher(batch).matches()) {
            return null;
        }

        StockEntryForm form = new StockEntryForm();
        form.setMedicineId(row.item.getMedicine().getId());
        form.setBranchId(branchId);
        form.setBatchNumber(batch);
        form.setManufactureDate(mfg);
        form.setExpiryDate(exp);
        form.setQuantity(accepted);
        form.setPurchasePrice(buy);
        form.setSellingPrice(sell);
        form.setNote(ev.po.getPoNumber() + " from " + ev.po.getSupplier().getCompanyName());

        StockEntryCheck sc = stockEntryService.check(ev.po.getPharmacy().getId(), form);
        for (String message : sc.getErrors().values()) {
            check.error(name + ": " + message);
        }
        for (String message : sc.getWarnings()) {
            check.warning(name + ": " + message);
        }
        return form;
    }

    private Integer parseCount(String text, String name, String label, ReceiveCheck check) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        try {
            int value = Integer.parseInt(text.trim());
            if (value < 0 || value > MAX_QUANTITY) {
                check.error(name + ": " + label + " must be between 0 and " + MAX_QUANTITY + ".");
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            check.error(name + ": " + label + " must be a whole number.");
            return null;
        }
    }

    private LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private BigDecimal parsePrice(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(text.trim());
            if (value.signum() <= 0 || value.compareTo(MAX_PRICE) > 0 || value.scale() > 2) {
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
