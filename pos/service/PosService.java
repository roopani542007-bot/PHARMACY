package com.pharmacy.pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.data.domain.PageRequest;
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
import com.pharmacy.billing.service.FefoAllocationService;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.repository.StockMovementRepository;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.entity.MedicineBatch;
import com.pharmacy.medicine.repository.MedicineRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;
import com.pharmacy.pos.entity.WalkInCustomer;
import com.pharmacy.pos.repository.PosStockRepository;
import com.pharmacy.pos.repository.WalkInCustomerRepository;

/**
 * Feature 19: counter (walk-in) billing.
 * One transaction does everything: FEFO batch picking with locked rows, stock reduction,
 * stock-history lines, the bill, and the audit line. If anything fails, nothing is saved.
 */
@Service
public class PosService {

    public static final Set<String> PAYMENT_METHODS = Set.of("CASH", "UPI", "CARD");
    private static final Pattern PHONE = Pattern.compile("^[0-9]{10,15}$");
    private static final int MAX_LINES = 60;
    private static final int MAX_QTY = 1000;

    /** One medicine in the counter cart. */
    public record CartLine(Long medicineId, int quantity) { }

    /** Everything the counter screen sends. */
    public record CheckoutRequest(List<CartLine> lines, Long walkInCustomerId, String customerName,
                                  String customerPhone, Integer customerAge, String doctorName,
                                  String prescriptionNumber, BigDecimal discount, String paymentMethod,
                                  BigDecimal amountReceived, String notes) { }

    /** One sellable batch, for the live price/stock preview on the counter screen. */
    public record BatchHit(int quantity, BigDecimal price, LocalDate expiry) { }

    /** One medicine in the counter search result. */
    public record StockHit(Long medicineId, String name, String strength, String dosageForm,
                           boolean requiresPrescription, int available, List<BatchHit> batches) { }

    private final FefoAllocationService fefoService;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository movementRepository;
    private final MedicineRepository medicineRepository;
    private final PharmacyRepository pharmacyRepository;
    private final UserRepository userRepository;
    private final WalkInCustomerRepository customerRepository;
    private final PosStockRepository posStockRepository;
    private final AuditService auditService;

    public PosService(FefoAllocationService fefoService, SaleRepository saleRepository,
                      SaleItemRepository saleItemRepository, InventoryRepository inventoryRepository,
                      StockMovementRepository movementRepository, MedicineRepository medicineRepository,
                      PharmacyRepository pharmacyRepository, UserRepository userRepository,
                      WalkInCustomerRepository customerRepository, PosStockRepository posStockRepository,
                      AuditService auditService) {
        this.fefoService = fefoService;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.medicineRepository = medicineRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.posStockRepository = posStockRepository;
        this.auditService = auditService;
    }

    /** Search box on the counter screen (name, generic name or exact barcode). */
    @Transactional(readOnly = true)
    public List<StockHit> search(Long pharmacyId, String query) {
        String q = query == null ? "" : query.trim();
        if (q.length() < 2) {
            return List.of();
        }
        List<Inventory> rows = posStockRepository.search(pharmacyId, q, LocalDate.now(), PageRequest.of(0, 150));
        Map<Long, List<Inventory>> byMedicine = new LinkedHashMap<>();
        for (Inventory row : rows) {
            byMedicine.computeIfAbsent(row.getBatch().getMedicine().getId(), k -> new ArrayList<>()).add(row);
        }
        List<StockHit> hits = new ArrayList<>();
        for (List<Inventory> group : byMedicine.values()) {
            Medicine m = group.get(0).getBatch().getMedicine();
            List<BatchHit> batches = new ArrayList<>();
            int total = 0;
            for (Inventory row : group) {
                batches.add(new BatchHit(row.getQuantity(), row.getBatch().getSellingPrice(),
                        row.getBatch().getExpiryDate()));
                total += row.getQuantity();
            }
            hits.add(new StockHit(m.getId(), m.getName(), m.getStrength(), m.getDosageForm(),
                    m.isRequiresPrescription(), total, batches));
            if (hits.size() >= 20) {
                break;
            }
        }
        return hits;
    }

    @Transactional
    public Sale checkout(User pharmacist, CheckoutRequest req) {
        Long pharmacyId = pharmacist.getPharmacy().getId();

        // ---- 1. Validate the cart (merge a medicine added twice into one line) ----
        if (req.lines() == null || req.lines().isEmpty()) {
            throw new BusinessException("Add at least one medicine to the bill.");
        }
        Map<Long, Integer> wanted = new LinkedHashMap<>();
        for (CartLine line : req.lines()) {
            if (line.medicineId() == null || line.quantity() < 1) {
                throw new BusinessException("Every line needs a medicine and a quantity of at least 1.");
            }
            wanted.merge(line.medicineId(), line.quantity(), Integer::sum);
        }
        if (wanted.size() > MAX_LINES) {
            throw new BusinessException("A bill can have at most " + MAX_LINES + " different medicines.");
        }
        Map<Long, Medicine> medicines = new LinkedHashMap<>();
        boolean needsPrescription = false;
        for (Map.Entry<Long, Integer> e : wanted.entrySet()) {
            if (e.getValue() > MAX_QTY) {
                throw new BusinessException("Quantity per medicine cannot be more than " + MAX_QTY + ".");
            }
            Medicine m = medicineRepository.findByIdAndPharmacyId(e.getKey(), pharmacyId)
                    .orElseThrow(() -> new BusinessException("A medicine on the bill was not found in this pharmacy."));
            if (!m.isActive()) {
                throw new BusinessException(m.getDisplayName() + " is inactive and cannot be sold.");
            }
            medicines.put(m.getId(), m);
            needsPrescription |= m.isRequiresPrescription();
        }

        // ---- 2. Prescription check (Rx medicines need the doctor, prescription number and patient) ----
        String doctor = clean(req.doctorName(), 120);
        String rxNumber = clean(req.prescriptionNumber(), 60);
        String customerName = clean(req.customerName(), 120);
        if (needsPrescription) {
            if (doctor == null || rxNumber == null) {
                throw new BusinessException("This bill has prescription-only medicines. "
                        + "Enter the doctor's name and the prescription number.");
            }
            if (customerName == null) {
                throw new BusinessException("Enter the patient's name for prescription-only medicines.");
            }
        }

        // ---- 3. Walk-in customer (optional; saved for next time when a phone number is given) ----
        WalkInCustomer customer = resolveCustomer(pharmacyId, req.walkInCustomerId(), customerName,
                clean(req.customerPhone(), 15), req.customerAge());
        if (customer != null && customerName == null) {
            customerName = customer.getName();
        }

        // ---- 4. Create the bill, then take stock FEFO ----
        Sale sale = new Sale();
        sale.setBillNumber("TMP-" + UUID.randomUUID().toString().substring(0, 20));
        sale.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        sale.setSaleType(SaleType.WALK_IN);
        sale.setWalkInCustomer(customer);
        sale.setWalkInName(customerName);
        sale.setTotalAmount(BigDecimal.ZERO);
        sale.setCreatedBy(userRepository.getReferenceById(pharmacist.getId()));
        sale.setDoctorName(doctor);
        sale.setPrescriptionNumber(rxNumber);
        sale.setNotes(clean(req.notes(), 500));
        sale = saleRepository.save(sale);
        String billNumber = String.format("POS-%06d", sale.getId());
        sale.setBillNumber(billNumber);

        BigDecimal subtotal = BigDecimal.ZERO;
        for (Medicine medicine : medicines.values()) {
            int qty = wanted.get(medicine.getId());
            List<FefoAllocationService.Allocation> allocations = fefoService.allocate(
                    pharmacyId, medicine.getId(), medicine.getDisplayName(), qty);
            for (FefoAllocationService.Allocation a : allocations) {
                Inventory inventory = a.inventory();
                int take = a.quantity();
                MedicineBatch batch = inventory.getBatch();

                inventory.setQuantity(inventory.getQuantity() - take);
                inventoryRepository.save(inventory);

                BigDecimal lineTotal = batch.getSellingPrice().multiply(BigDecimal.valueOf(take));
                SaleItem line = new SaleItem();
                line.setSale(sale);
                line.setBatch(batch);
                line.setBranch(inventory.getBranch());
                line.setMedicine(medicine);
                line.setMedicineName(medicine.getDisplayName());
                line.setBatchNumber(batch.getBatchNumber());
                line.setExpiryDate(batch.getExpiryDate());
                line.setQuantity(take);
                line.setUnitPrice(batch.getSellingPrice());
                line.setLineTotal(lineTotal);
                saleItemRepository.save(line);

                StockMovement movement = new StockMovement();
                movement.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
                movement.setBranch(inventory.getBranch());
                movement.setBatch(batch);
                movement.setMovementType(MovementType.SALE);
                movement.setQuantityChange(-take);
                movement.setQuantityAfter(inventory.getQuantity());
                movement.setReason("Counter sale " + billNumber);
                movement.setPerformedBy(userRepository.getReferenceById(pharmacist.getId()));
                movementRepository.save(movement);

                subtotal = subtotal.add(lineTotal);
            }
        }

        // ---- 5. Discount and payment ----
        BigDecimal discount = req.discount() == null ? BigDecimal.ZERO : req.discount().setScale(2, RoundingMode.HALF_UP);
        if (discount.signum() < 0 || discount.compareTo(subtotal) > 0) {
            throw new BusinessException("The discount must be between 0 and the bill total (Rs. " + subtotal + ").");
        }
        BigDecimal total = subtotal.subtract(discount);
        String method = req.paymentMethod() == null ? "" : req.paymentMethod().trim().toUpperCase();
        if (!PAYMENT_METHODS.contains(method)) {
            throw new BusinessException("Choose a payment method: Cash, UPI or Card.");
        }
        BigDecimal received;
        BigDecimal change = BigDecimal.ZERO;
        if ("CASH".equals(method)) {
            if (req.amountReceived() == null) {
                throw new BusinessException("Enter the cash received from the customer.");
            }
            received = req.amountReceived().setScale(2, RoundingMode.HALF_UP);
            if (received.compareTo(total) < 0) {
                throw new BusinessException("Cash received (Rs. " + received + ") is less than the bill total (Rs. " + total + ").");
            }
            change = received.subtract(total);
        } else {
            received = total;
        }

        sale.setSubtotal(subtotal);
        sale.setDiscountAmount(discount);
        sale.setTotalAmount(total);
        sale.setPaymentMethod(method);
        sale.setAmountReceived(received);
        sale.setChangeReturned(change);
        sale = saleRepository.save(sale);

        auditService.log(pharmacist, pharmacyId, "POS_SALE", "Sale", sale.getId(),
                billNumber + " total Rs. " + total + " (" + method + "), " + wanted.size() + " medicine(s)"
                        + (discount.signum() > 0 ? ", discount Rs. " + discount : ""));
        return sale;
    }

    // ------------------------------------------------------------------------------------

    private WalkInCustomer resolveCustomer(Long pharmacyId, Long id, String name, String phone, Integer age) {
        if (age != null && (age < 0 || age > 120)) {
            throw new BusinessException("Enter a valid age.");
        }
        if (id != null) {
            return customerRepository.findByIdAndPharmacyId(id, pharmacyId)
                    .orElseThrow(() -> new BusinessException("That customer was not found."));
        }
        if (phone == null) {
            return null;                       // anonymous counter sale: only the name is kept on the bill
        }
        String digits = phone.replaceAll("[\\s-]", "");
        if (!PHONE.matcher(digits).matches()) {
            throw new BusinessException("Enter a valid phone number (digits only).");
        }
        WalkInCustomer existing = customerRepository.findByPharmacyIdAndPhone(pharmacyId, digits).orElse(null);
        if (existing != null) {
            return existing;
        }
        if (name == null) {
            throw new BusinessException("Enter the customer's name to save the phone number.");
        }
        WalkInCustomer created = new WalkInCustomer();
        created.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        created.setName(name);
        created.setPhone(digits);
        created.setAge(age);
        return customerRepository.save(created);
    }

    static String clean(String value, int max) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.isEmpty()) {
            return null;
        }
        return v.length() > max ? v.substring(0, max) : v;
    }
}
