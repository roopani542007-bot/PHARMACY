package com.pharmacy.purchase.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.storage.SecureFileStorage;
import com.pharmacy.notification.service.NotificationService;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.entity.PurchaseOrderItem;
import com.pharmacy.purchase.entity.PurchaseStatus;
import com.pharmacy.purchase.repository.PurchaseOrderItemRepository;
import com.pharmacy.purchase.repository.PurchaseOrderRepository;
import com.pharmacy.supplier.entity.SupplierProduct;
import com.pharmacy.supplier.repository.SupplierProductRepository;

/** The SUPPLIER side of purchasing: quote or decline, confirm, update dates, dispatch, upload invoice. */
@Service
public class SupplierOrderService {

    public static final String INVOICE_FOLDER = "invoices";
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999.99");

    private final PurchaseOrderRepository orderRepository;
    private final PurchaseOrderItemRepository itemRepository;
    private final SecureFileStorage storage;
    private final NotificationService notificationService;
    private final SupplierProductRepository productRepository;

    public SupplierOrderService(PurchaseOrderRepository orderRepository,
                                PurchaseOrderItemRepository itemRepository,
                                SecureFileStorage storage,
                                NotificationService notificationService,
                                SupplierProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.storage = storage;
        this.notificationService = notificationService;
        this.productRepository = productRepository;
    }

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public List<PurchaseOrder> list(Long supplierId, Collection<PurchaseStatus> statuses) {
        return orderRepository.findBySupplierIdAndStatusInOrderByIdDesc(supplierId, statuses);
    }

    @Transactional(readOnly = true)
    public PurchaseOrder get(Long supplierId, Long poId) {
        return orderRepository.findByIdAndSupplierId(poId, supplierId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found"));
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderItem> items(Long poId) {
        return itemRepository.findByPurchaseOrderIdOrderByIdAsc(poId);
    }

    /** "Medicine requirements": total quantity requested per medicine in the open requests. */
    @Transactional(readOnly = true)
    public List<Object[]> requirements(Long supplierId) {
        return itemRepository.requirements(supplierId, PurchaseStatus.REQUESTED);
    }

    @Transactional(readOnly = true)
    public long count(Long supplierId, PurchaseStatus status) {
        return orderRepository.countBySupplierIdAndStatus(supplierId, status);
    }

    /** Medicine of the supplier's catalogue for each order line (used to show dates on the quote form). */
    @Transactional(readOnly = true)
    public Map<Long, SupplierProduct> productsByItem(Long supplierId, List<PurchaseOrderItem> items) {
        Map<Long, SupplierProduct> map = new java.util.HashMap<>();
        for (PurchaseOrderItem i : items) {
            SupplierProduct p = i.getSupplierProduct() != null ? i.getSupplierProduct()
                    : productRepository.findMatch(supplierId, i.getMedicineName()).orElse(null);
            if (p != null) {
                map.put(i.getId(), p);
            }
        }
        return map;
    }

    /** Fills the manufactured/expiry date of lines that do not have it yet (older orders). */
    @Transactional
    public List<PurchaseOrderItem> itemsWithDates(PurchaseOrder po) {
        List<PurchaseOrderItem> items = itemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId());
        if (po.getStatus() == PurchaseStatus.REQUESTED || po.getStatus() == PurchaseStatus.DRAFT) {
            return items;
        }
        for (PurchaseOrderItem i : items) {
            if (i.getManufactureDate() == null || i.getExpiryDate() == null || i.getSupplierProduct() == null) {
                linkProduct(po, i);
                itemRepository.save(i);
            }
        }
        return items;
    }

    private void linkProduct(PurchaseOrder po, PurchaseOrderItem item) {
        SupplierProduct p = item.getSupplierProduct() != null ? item.getSupplierProduct()
                : productRepository.findMatch(po.getSupplier().getId(), item.getMedicineName()).orElse(null);
        if (p == null) {
            return;
        }
        item.setSupplierProduct(p);
        if (item.getManufactureDate() == null) {
            item.setManufactureDate(p.getManufactureDate());
        }
        if (item.getExpiryDate() == null) {
            item.setExpiryDate(p.getExpiryDate());
        }
    }

    // ------------------------------------------------------------------ actions

    /** Gives a price for EVERY item plus an expected delivery date. */
    @Transactional
    public void quote(Long supplierId, Long poId, Map<Long, String> priceTexts, String expectedDateText, String note) {
        PurchaseOrder po = get(supplierId, poId);
        requireStatus(po, PurchaseStatus.REQUESTED, "Only a new request can be quoted.");

        BigDecimal total = BigDecimal.ZERO;
        List<PurchaseOrderItem> items = itemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId());
        for (PurchaseOrderItem item : items) {
            BigDecimal price = parseAmount(priceTexts.get(item.getId()),
                    "Unit price for " + item.getMedicineName());
            item.setQuotedUnitPrice(price);
            linkProduct(po, item);
            total = total.add(price.multiply(BigDecimal.valueOf(item.getQuantityRequested())));
        }
        LocalDate expected = parseFutureDate(expectedDateText, "Expected delivery date");
        String cleanNote = cleanNote(note, 500);

        itemRepository.saveAll(items);
        po.setQuoteTotal(total);
        po.setExpectedDeliveryDate(expected);
        po.setSupplierNote(cleanNote);
        po.setStatus(PurchaseStatus.QUOTED);
        orderRepository.save(po);
        tellPharmacy(po, "Quotation received", po.getSupplier().getCompanyName()
                + " sent a quotation for " + po.getPoNumber() + ".");
    }

    @Transactional
    public void decline(Long supplierId, Long poId, String reason) {
        PurchaseOrder po = get(supplierId, poId);
        requireStatus(po, PurchaseStatus.REQUESTED, "Only a new request can be declined.");
        String text = reason == null ? "" : reason.trim();
        if (text.length() < 5 || text.length() > 400) {
            throw new BusinessException("Please write a reason (5 to 400 characters).");
        }
        po.setSupplierNote(text);
        po.setStatus(PurchaseStatus.DECLINED);
        orderRepository.save(po);
        tellPharmacy(po, "Request declined", po.getSupplier().getCompanyName()
                + " declined " + po.getPoNumber() + ": " + text);
    }

    /** Confirms a purchase order that the pharmacy placed. The expected date can be changed here. */
    @Transactional
    public void confirm(Long supplierId, Long poId, String expectedDateText) {
        PurchaseOrder po = get(supplierId, poId);
        requireStatus(po, PurchaseStatus.ORDERED, "Only a placed purchase order can be confirmed.");
        if (expectedDateText != null && !expectedDateText.isBlank()) {
            po.setExpectedDeliveryDate(parseFutureDate(expectedDateText, "Expected delivery date"));
        }
        po.setStatus(PurchaseStatus.CONFIRMED);
        orderRepository.save(po);
        tellPharmacy(po, "Order confirmed", po.getPoNumber() + " was confirmed by the supplier.");
    }

    @Transactional
    public void updateExpectedDate(Long supplierId, Long poId, String expectedDateText) {
        PurchaseOrder po = get(supplierId, poId);
        if (po.getStatus() != PurchaseStatus.CONFIRMED && po.getStatus() != PurchaseStatus.DISPATCHED) {
            throw new BusinessException("The delivery date can be changed only after confirming the order and before it is received.");
        }
        po.setExpectedDeliveryDate(parseFutureDate(expectedDateText, "Expected delivery date"));
        orderRepository.save(po);
        tellPharmacy(po, "Delivery date updated", po.getPoNumber() + " is now expected on "
                + po.getExpectedDeliveryDate() + ".");
    }

    @Transactional
    public void dispatch(Long supplierId, Long poId, String note) {
        PurchaseOrder po = get(supplierId, poId);
        requireStatus(po, PurchaseStatus.CONFIRMED, "Only a confirmed purchase order can be dispatched.");
        po.setDispatchNote(cleanNote(note, 255));
        po.setDispatchedAt(LocalDateTime.now());
        po.setStatus(PurchaseStatus.DISPATCHED);
        orderRepository.save(po);
        tellPharmacy(po, "Order dispatched", po.getPoNumber() + " was dispatched by the supplier.");
    }

    @Transactional
    public void uploadInvoice(Long supplierId, Long poId, String invoiceNumber, String amountText, MultipartFile file) {
        PurchaseOrder po = get(supplierId, poId);
        if (po.getStatus() != PurchaseStatus.DISPATCHED && po.getStatus() != PurchaseStatus.RECEIVED) {
            throw new BusinessException("An invoice can be uploaded after the order is dispatched.");
        }
        String number = invoiceNumber == null ? "" : invoiceNumber.trim();
        if (number.isEmpty() || number.length() > 50) {
            throw new BusinessException("Enter the invoice number (up to 50 characters).");
        }
        BigDecimal amount = parseAmount(amountText, "Invoice amount");
        SecureFileStorage.Stored stored = storage.store(file, INVOICE_FOLDER);

        po.setInvoiceNumber(number);
        po.setInvoiceAmount(amount);
        po.setInvoiceFile(stored.storedName());
        po.setInvoiceContentType(stored.contentType());
        po.setInvoiceUploadedAt(LocalDateTime.now());
        orderRepository.save(po);
        tellPharmacy(po, "Invoice uploaded", "Invoice " + number + " was uploaded for " + po.getPoNumber() + ".");
    }

    // ------------------------------------------------------------------ helpers

    private void requireStatus(PurchaseOrder po, PurchaseStatus expected, String message) {
        if (po.getStatus() != expected) {
            throw new BusinessException(message + " (current status: " + po.getStatus().getLabel() + ")");
        }
    }

    private BigDecimal parseAmount(String text, String label) {
        if (text == null || text.isBlank()) {
            throw new BusinessException(label + " is required.");
        }
        BigDecimal value;
        try {
            value = new BigDecimal(text.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException(label + " must be a number, for example 125.50.");
        }
        if (value.signum() <= 0 || value.compareTo(MAX_AMOUNT) > 0 || value.scale() > 2) {
            throw new BusinessException(label + " must be greater than 0, with at most 2 decimal places.");
        }
        return value;
    }

    private LocalDate parseFutureDate(String text, String label) {
        if (text == null || text.isBlank()) {
            throw new BusinessException(label + " is required.");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException(label + " is not a valid date.");
        }
        if (date.isBefore(LocalDate.now()) || date.isAfter(LocalDate.now().plusDays(365))) {
            throw new BusinessException(label + " must be between today and one year from now.");
        }
        return date;
    }

    private String cleanNote(String note, int max) {
        String text = (note == null || note.isBlank()) ? null : note.trim();
        if (text != null && text.length() > max) {
            throw new BusinessException("The note must be at most " + max + " characters.");
        }
        return text;
    }

    private void tellPharmacy(PurchaseOrder po, String title, String message) {
        notificationService.notifyPharmacists(po.getPharmacy().getId(), title, message,
                "/pharmacist/purchases/" + po.getId());
    }
}
