package com.pharmacy.order.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Payment;
import com.pharmacy.billing.entity.PaymentStatus;
import com.pharmacy.billing.repository.PaymentRepository;
import com.pharmacy.cart.entity.Cart;
import com.pharmacy.cart.entity.CartItem;
import com.pharmacy.cart.repository.CartItemRepository;
import com.pharmacy.cart.repository.CartRepository;
import com.pharmacy.catalogue.dto.StockInfo;
import com.pharmacy.catalogue.service.CatalogueService;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.customer.entity.Customer;
import com.pharmacy.customer.repository.CustomerRepository;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.notification.service.NotificationService;
import com.pharmacy.order.dto.TimelineStep;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderItem;
import com.pharmacy.order.entity.OrderStatus;
import com.pharmacy.order.entity.OrderStatusHistory;
import com.pharmacy.order.repository.CustomerOrderRepository;
import com.pharmacy.order.repository.OrderItemRepository;
import com.pharmacy.order.repository.OrderStatusHistoryRepository;
import com.pharmacy.prescription.entity.Prescription;
import com.pharmacy.prescription.entity.PrescriptionStatus;
import com.pharmacy.prescription.repository.PrescriptionRepository;

/** Placing, listing and cancelling orders (the customer side). */
@Service
public class OrderService {

    public static final String PAYMENT_METHOD = "COD";

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CustomerRepository customerRepository;
    private final CatalogueService catalogueService;
    private final PrescriptionRepository prescriptionRepository;
    private final CustomerOrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final PaymentRepository paymentRepository;
    private final OrderStatusService statusService;
    private final NotificationService notificationService;

    public OrderService(CartRepository cartRepository,
                        CartItemRepository cartItemRepository,
                        CustomerRepository customerRepository,
                        CatalogueService catalogueService,
                        PrescriptionRepository prescriptionRepository,
                        CustomerOrderRepository orderRepository,
                        OrderItemRepository orderItemRepository,
                        OrderStatusHistoryRepository historyRepository,
                        PaymentRepository paymentRepository,
                        OrderStatusService statusService,
                        NotificationService notificationService) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.customerRepository = customerRepository;
        this.catalogueService = catalogueService;
        this.prescriptionRepository = prescriptionRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
        this.paymentRepository = paymentRepository;
        this.statusService = statusService;
        this.notificationService = notificationService;
    }

    /** Prescriptions the customer may attach at checkout. */
    @Transactional(readOnly = true)
    public List<Prescription> usablePrescriptions(Long customerId, Long pharmacyId) {
        return prescriptionRepository.findUsable(customerId, pharmacyId,
                EnumSet.of(PrescriptionStatus.PENDING, PrescriptionStatus.APPROVED));
    }

    /**
     * Turns the cart into an order. Checks stock, the prescription rule and the delivery address.
     * Stock is NOT taken yet: that happens when the pharmacist confirms the order.
     */
    @Transactional
    public CustomerOrder placeOrder(User customer, Long prescriptionId) {
        Cart cart = cartRepository.findByCustomerId(customer.getId())
                .orElseThrow(() -> new BusinessException("Your cart is empty."));
        List<CartItem> cartItems = cartItemRepository.findByCartIdOrderByIdAsc(cart.getId());
        if (cartItems.isEmpty() || cart.getPharmacy() == null) {
            throw new BusinessException("Your cart is empty.");
        }
        Long pharmacyId = cart.getPharmacy().getId();

        Customer profile = customerRepository.findByUserId(customer.getId())
                .orElseThrow(() -> new BusinessException(
                        "Please add your delivery address in My Profile before placing an order."));

        // Check every line again NOW (stock may have changed since the item was added)
        List<OrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        boolean needsPrescription = false;
        for (CartItem ci : cartItems) {
            Medicine medicine = ci.getMedicine();
            if (!medicine.isActive() || !medicine.getPharmacy().getId().equals(pharmacyId)) {
                throw new BusinessException(medicine.getDisplayName() + " is no longer available. Please remove it from your cart.");
            }
            StockInfo stock = catalogueService.stockInfo(pharmacyId, medicine.getId());
            if (stock.getUnits() < ci.getQuantity()) {
                throw new BusinessException("Only " + stock.getUnits() + " units of " + medicine.getDisplayName()
                        + " are available now. Please update your cart.");
            }
            if (medicine.isRequiresPrescription()) {
                needsPrescription = true;
            }
            OrderItem oi = new OrderItem();
            oi.setMedicine(medicine);
            oi.setMedicineName(medicine.getDisplayName());
            oi.setQuantity(ci.getQuantity());
            oi.setEstimatedUnitPrice(stock.getUnitPrice());
            items.add(oi);
            total = total.add(oi.getEstimatedLineTotal());
        }

        // Prescription rule
        Prescription prescription = null;
        if (needsPrescription) {
            if (prescriptionId == null) {
                throw new BusinessException("Your cart has prescription medicines. "
                        + "Please upload a prescription and select it before placing the order.");
            }
            prescription = prescriptionRepository.findByIdAndCustomerId(prescriptionId, customer.getId())
                    .orElseThrow(() -> new BusinessException("The selected prescription was not found."));
            if (!prescription.getPharmacy().getId().equals(pharmacyId)) {
                throw new BusinessException("The selected prescription was uploaded for a different pharmacy.");
            }
            if (prescription.getStatus() != PrescriptionStatus.PENDING
                    && prescription.getStatus() != PrescriptionStatus.APPROVED) {
                throw new BusinessException("The selected prescription cannot be used (status: "
                        + prescription.getStatus().getLabel() + ").");
            }
            if (orderRepository.findByPrescriptionId(prescription.getId()).isPresent()) {
                throw new BusinessException("This prescription is already linked to another order.");
            }
        }

        // Create the order
        CustomerOrder order = new CustomerOrder();
        order.setOrderNumber("TMP-" + UUID.randomUUID().toString().substring(0, 20));
        order.setCustomer(customer);
        order.setPharmacy(cart.getPharmacy());
        order.setPrescription(prescription);
        order.setStatus(OrderStatus.PLACED);
        order.setDeliveryName(customer.getFullName());
        order.setDeliveryPhone(customer.getPhone());
        order.setDeliveryAddress(profile.getAddressLine());
        order.setDeliveryCity(profile.getCity());
        order.setDeliveryPostalCode(profile.getPostalCode());
        order.setEstimatedTotal(total);
        order.setPaymentMethod(PAYMENT_METHOD);
        order = orderRepository.save(order);
        order.setOrderNumber(String.format("ORD-%06d", order.getId()));

        for (OrderItem oi : items) {
            oi.setOrder(order);
            orderItemRepository.save(oi);
        }

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setAmount(total);
        payment.setMethod(PAYMENT_METHOD);
        payment.setStatus(PaymentStatus.PENDING);
        paymentRepository.save(payment);

        // Tracking history: Stage 1, and the prescription stages if needed
        OrderStatusHistory placed = new OrderStatusHistory();
        placed.setOrder(order);
        placed.setStatus(OrderStatus.PLACED);
        placed.setNote("Order placed by the customer");
        placed.setChangedBy(customer);
        historyRepository.save(placed);

        if (prescription != null) {
            statusService.changeStatus(order, OrderStatus.PRESCRIPTION_REVIEW,
                    "Prescription submitted for review", customer, false);
            if (prescription.getStatus() == PrescriptionStatus.APPROVED) {
                statusService.changeStatus(order, OrderStatus.PRESCRIPTION_APPROVED,
                        "The linked prescription was already approved by the pharmacist", customer, false);
            }
        }

        // Empty the cart
        cartItemRepository.deleteByCartId(cart.getId());
        cart.setPharmacy(null);
        cartRepository.save(cart);

        notificationService.notifyUser(customer.getId(), "Order placed",
                "Your order " + order.getOrderNumber() + " was placed. We will keep you updated.",
                "/customer/orders/" + order.getId());
        notificationService.notifyPharmacists(pharmacyId, "New order " + order.getOrderNumber(),
                "A new order was placed by " + customer.getFullName() + ".", "/pharmacist/orders/" + order.getId());
        return order;
    }

    @Transactional
    public void cancelByCustomer(User customer, Long orderId) {
        CustomerOrder order = orderRepository.findByIdAndCustomerId(orderId, customer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!order.getStatus().isBeforeConfirmation()) {
            throw new BusinessException("This order can no longer be cancelled. Please contact the pharmacy.");
        }
        statusService.changeStatus(order, OrderStatus.CANCELLED, "Cancelled by the customer", customer, false);
        notificationService.notifyPharmacists(order.getPharmacy().getId(), "Order cancelled",
                "Order " + order.getOrderNumber() + " was cancelled by the customer.",
                "/pharmacist/orders/" + order.getId());
    }

    // ------------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public List<CustomerOrder> ordersOfCustomer(Long customerId) {
        return orderRepository.findByCustomerIdOrderByIdDesc(customerId);
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> recentOrdersOfCustomer(Long customerId) {
        return orderRepository.findTop3ByCustomerIdOrderByIdDesc(customerId);
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> activeOrdersOfCustomer(Long customerId) {
        List<CustomerOrder> active = new ArrayList<>();
        for (CustomerOrder o : orderRepository.findByCustomerIdOrderByIdDesc(customerId)) {
            if (!o.getStatus().isFinished()) {
                active.add(o);
            }
        }
        return active;
    }

    @Transactional(readOnly = true)
    public CustomerOrder getForCustomer(Long customerId, Long orderId) {
        return orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    @Transactional(readOnly = true)
    public CustomerOrder getForPharmacy(Long pharmacyId, Long orderId) {
        return orderRepository.findByIdAndPharmacyId(orderId, pharmacyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    @Transactional(readOnly = true)
    public List<OrderItem> items(Long orderId) {
        return orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
    }

    @Transactional(readOnly = true)
    public List<OrderStatusHistory> history(Long orderId) {
        return historyRepository.findByOrderIdOrderByIdAsc(orderId);
    }

    @Transactional(readOnly = true)
    public Payment payment(Long orderId) {
        return paymentRepository.findByOrderId(orderId).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<CustomerOrder> ordersOfPharmacy(Long pharmacyId, OrderStatus status) {
        return (status == null)
                ? orderRepository.findByPharmacyIdOrderByIdDesc(pharmacyId)
                : orderRepository.findByPharmacyIdAndStatusOrderByIdDesc(pharmacyId, status);
    }

    /**
     * Builds the 9-stage tracking timeline of Feature 10.
     * Orders without a prescription skip the two prescription stages.
     */
    public List<TimelineStep> timeline(CustomerOrder order, List<OrderStatusHistory> history) {
        List<OrderStatus> stages = new ArrayList<>();
        stages.add(OrderStatus.PLACED);
        if (order.getPrescription() != null) {
            stages.add(OrderStatus.PRESCRIPTION_REVIEW);
            stages.add(OrderStatus.PRESCRIPTION_APPROVED);
        }
        stages.add(OrderStatus.CONFIRMED);
        stages.add(OrderStatus.PACKED);
        stages.add(OrderStatus.ASSIGNED_FOR_DELIVERY);
        stages.add(OrderStatus.PICKED_UP);
        stages.add(OrderStatus.OUT_FOR_DELIVERY);
        stages.add(OrderStatus.DELIVERED);

        Map<OrderStatus, OrderStatusHistory> first = new HashMap<>();
        for (OrderStatusHistory h : history) {
            first.putIfAbsent(h.getStatus(), h);
        }
        int lastDone = -1;
        for (int i = 0; i < stages.size(); i++) {
            if (first.containsKey(stages.get(i))) {
                lastDone = i;
            }
        }

        List<TimelineStep> steps = new ArrayList<>();
        for (int i = 0; i < stages.size(); i++) {
            OrderStatus stage = stages.get(i);
            OrderStatusHistory h = first.get(stage);
            boolean done = i <= lastDone;
            boolean current = (i == lastDone) && !order.getStatus().isFinished();
            steps.add(new TimelineStep(stage.getLabel(), done, current,
                    h == null ? null : h.getCreatedAt(), h == null ? null : h.getNote()));
        }
        return steps;
    }
}
