package com.pharmacy.billing.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.billing.entity.Payment;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.entity.SaleItem;
import com.pharmacy.billing.repository.PaymentRepository;
import com.pharmacy.billing.repository.SaleItemRepository;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.repository.StockMovementRepository;
import com.pharmacy.medicine.entity.MedicineBatch;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderItem;
import com.pharmacy.order.repository.CustomerOrderRepository;
import com.pharmacy.pharmacy.repository.PharmacyRepository;

/**
 * Creates the bill for an order, takes the stock out of the inventory (FEFO)
 * and writes the stock-history lines. Everything succeeds together or nothing is saved.
 */
@Service
public class BillingService {

    private final FefoAllocationService fefoService;
    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final InventoryRepository inventoryRepository;
    private final StockMovementRepository movementRepository;
    private final PaymentRepository paymentRepository;
    private final CustomerOrderRepository orderRepository;
    private final PharmacyRepository pharmacyRepository;
    private final UserRepository userRepository;

    public BillingService(FefoAllocationService fefoService,
                          SaleRepository saleRepository,
                          SaleItemRepository saleItemRepository,
                          InventoryRepository inventoryRepository,
                          StockMovementRepository movementRepository,
                          PaymentRepository paymentRepository,
                          CustomerOrderRepository orderRepository,
                          PharmacyRepository pharmacyRepository,
                          UserRepository userRepository) {
        this.fefoService = fefoService;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Sale createSaleForOrder(User pharmacist, CustomerOrder order, List<OrderItem> items) {
        Long pharmacyId = order.getPharmacy().getId();

        // 1. Create the bill first (we need its id), with a temporary number
        Sale sale = new Sale();
        sale.setBillNumber("TMP-" + UUID.randomUUID().toString().substring(0, 20));
        sale.setPharmacy(pharmacyRepository.getReferenceById(pharmacyId));
        sale.setOrder(order);
        sale.setCustomer(order.getCustomer());
        sale.setTotalAmount(BigDecimal.ZERO);
        sale.setCreatedBy(userRepository.getReferenceById(pharmacist.getId()));
        sale = saleRepository.save(sale);
        sale.setBillNumber(String.format("BILL-%06d", sale.getId()));

        // 2. For every medicine: pick batches by FEFO, reduce stock, add bill lines, log movements
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItem item : items) {
            List<FefoAllocationService.Allocation> allocations = fefoService.allocate(
                    pharmacyId, item.getMedicine().getId(), item.getMedicineName(), item.getQuantity());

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
                line.setMedicine(item.getMedicine());
                line.setMedicineName(item.getMedicineName());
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
                movement.setReason("Sale " + sale.getBillNumber() + " for order " + order.getOrderNumber());
                movement.setPerformedBy(userRepository.getReferenceById(pharmacist.getId()));
                movementRepository.save(movement);

                total = total.add(lineTotal);
            }
        }

        // 3. Final totals
        sale.setTotalAmount(total);
        saleRepository.save(sale);
        order.setFinalTotal(total);
        orderRepository.save(order);
        Payment payment = paymentRepository.findByOrderId(order.getId()).orElse(null);
        if (payment != null) {
            payment.setAmount(total);
            paymentRepository.save(payment);
        }
        return sale;
    }
}
