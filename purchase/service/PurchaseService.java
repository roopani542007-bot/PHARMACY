package com.pharmacy.purchase.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.repository.MedicineRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.entity.PurchaseOrderItem;
import com.pharmacy.purchase.entity.PurchasePaymentStatus;
import com.pharmacy.purchase.entity.PurchaseStatus;
import com.pharmacy.purchase.repository.PurchaseOrderItemRepository;
import com.pharmacy.purchase.repository.PurchaseOrderRepository;
import com.pharmacy.supplier.entity.Supplier;
import com.pharmacy.supplier.repository.SupplierRepository;

/** The PHARMACY side of purchasing: create a request, add items, send it, accept a quotation, pay. */
@Service
public class PurchaseService {

    private static final int MAX_ITEM_QUANTITY = 1000000;

    private final PurchaseOrderRepository orderRepository;
    private final PurchaseOrderItemRepository itemRepository;
    private final SupplierRepository supplierRepository;
    private final MedicineRepository medicineRepository;
    private final PharmacyRepository pharmacyRepository;
    private final UserRepository userRepository;

    public PurchaseService(PurchaseOrderRepository orderRepository,
                           PurchaseOrderItemRepository itemRepository,
                           SupplierRepository supplierRepository,
                           MedicineRepository medicineRepository,
                           PharmacyRepository pharmacyRepository,
                           UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.supplierRepository = supplierRepository;
        this.medicineRepository = medicineRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.userRepository = userRepository;
    }

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public List<PurchaseOrder> list(Long pharmacyId) {
        return orderRepository.findByPharmacyIdOrderByIdDesc(pharmacyId);
    }

    @Transactional(readOnly = true)
    public PurchaseOrder get(Long pharmacyId, Long poId) {
        return orderRepository.findByIdAndPharmacyId(poId, pharmacyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Purchase order not found"));
    }

    @Transactional(readOnly = true)
    public List<PurchaseOrderItem> items(Long poId) {
        return itemRepository.findByPurchaseOrderIdOrderByIdAsc(poId);
    }

    // ------------------------------------------------------------------ actions

    @Transactional
    public PurchaseOrder create(User staff, Long supplierId, String notes) {
        if (supplierId == null) {
            throw new BusinessException("Please choose a supplier.");
        }
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new BusinessException("Please choose a valid supplier."));
        String cleanNotes = (notes == null || notes.isBlank()) ? null : notes.trim();
        if (cleanNotes != null && cleanNotes.length() > 300) {
            throw new BusinessException("Notes must be at most 300 characters.");
        }

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("TMP-" + UUID.randomUUID().toString().substring(0, 20));
        po.setPharmacy(pharmacyRepository.getReferenceById(staff.getPharmacy().getId()));
        po.setSupplier(supplier);
        po.setCreatedBy(userRepository.getReferenceById(staff.getId()));
        po.setStatus(PurchaseStatus.DRAFT);
        po.setNotes(cleanNotes);
        po = orderRepository.save(po);
        po.setPoNumber(String.format("PO-%06d", po.getId()));
        return po;
    }

    @Transactional
    public void addItem(User staff, Long poId, Long medicineId, Integer quantity) {
        PurchaseOrder po = draft(staff, poId);
        if (medicineId == null) {
            throw new BusinessException("Please choose a medicine.");
        }
        if (quantity == null || quantity < 1 || quantity > MAX_ITEM_QUANTITY) {
            throw new BusinessException("Quantity must be between 1 and " + MAX_ITEM_QUANTITY + ".");
        }
        Medicine medicine = medicineRepository.findByIdAndPharmacyId(medicineId, staff.getPharmacy().getId())
                .filter(Medicine::isActive)
                .orElseThrow(() -> new BusinessException("Please choose an active medicine from your catalogue."));

        PurchaseOrderItem item = itemRepository.findByPurchaseOrderIdAndMedicineId(po.getId(), medicine.getId())
                .orElseGet(() -> {
                    PurchaseOrderItem i = new PurchaseOrderItem();
                    i.setPurchaseOrder(po);
                    i.setMedicine(medicine);
                    i.setMedicineName(medicine.getDisplayName());
                    return i;
                });
        long total = (long) item.getQuantityRequested() + quantity;
        if (total > MAX_ITEM_QUANTITY) {
            throw new BusinessException("The total quantity for one medicine cannot exceed " + MAX_ITEM_QUANTITY + ".");
        }
        item.setQuantityRequested((int) total);
        itemRepository.save(item);
    }

    @Transactional
    public void removeItem(User staff, Long poId, Long itemId) {
        PurchaseOrder po = draft(staff, poId);
        PurchaseOrderItem item = itemRepository.findByIdAndPurchaseOrderId(itemId, po.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found"));
        itemRepository.delete(item);
    }

    /** Sends the request to the supplier. The supplier now sees it under "Purchase Requests". */
    @Transactional
    public void send(User staff, Long poId) {
        PurchaseOrder po = draft(staff, poId);
        if (itemRepository.findByPurchaseOrderIdOrderByIdAsc(po.getId()).isEmpty()) {
            throw new BusinessException("Add at least one medicine before sending the request.");
        }
        po.setStatus(PurchaseStatus.REQUESTED);
        orderRepository.save(po);
    }

    /** Accept the supplier's quotation (it becomes a purchase order) or reject it. */
    @Transactional
    public void decideQuote(User staff, Long poId, boolean accept) {
        PurchaseOrder po = get(staff.getPharmacy().getId(), poId);
        if (po.getStatus() != PurchaseStatus.QUOTED) {
            throw new BusinessException("There is no quotation waiting for your decision.");
        }
        po.setStatus(accept ? PurchaseStatus.ORDERED : PurchaseStatus.CANCELLED);
        orderRepository.save(po);
    }

    @Transactional
    public void cancel(User staff, Long poId) {
        PurchaseOrder po = get(staff.getPharmacy().getId(), poId);
        PurchaseStatus s = po.getStatus();
        if (s != PurchaseStatus.DRAFT && s != PurchaseStatus.REQUESTED
                && s != PurchaseStatus.QUOTED && s != PurchaseStatus.ORDERED) {
            throw new BusinessException("This purchase order can no longer be cancelled (status: " + s.getLabel() + ").");
        }
        po.setStatus(PurchaseStatus.CANCELLED);
        orderRepository.save(po);
    }

    @Transactional
    public void markPaid(User staff, Long poId) {
        PurchaseOrder po = get(staff.getPharmacy().getId(), poId);
        if (po.getStatus() != PurchaseStatus.RECEIVED) {
            throw new BusinessException("Only a received purchase order can be marked as paid.");
        }
        if (po.getPaymentStatus() == PurchasePaymentStatus.PAID) {
            throw new BusinessException("This purchase order is already paid.");
        }
        po.setPaymentStatus(PurchasePaymentStatus.PAID);
        po.setPaidAt(LocalDateTime.now());
        orderRepository.save(po);
    }

    private PurchaseOrder draft(User staff, Long poId) {
        PurchaseOrder po = get(staff.getPharmacy().getId(), poId);
        if (po.getStatus() != PurchaseStatus.DRAFT) {
            throw new BusinessException("Only a draft request can be changed.");
        }
        return po;
    }
}
