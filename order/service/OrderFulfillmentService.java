package com.pharmacy.order.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.service.BillingService;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderItem;
import com.pharmacy.order.entity.OrderStatus;
import com.pharmacy.order.repository.CustomerOrderRepository;
import com.pharmacy.order.repository.OrderItemRepository;

/** What the PHARMACIST does with an order: confirm and bill, pack, or reject. */
@Service
public class OrderFulfillmentService {

    @org.springframework.beans.factory.annotation.Autowired
    private com.pharmacy.audit.service.AuditService auditService;

    private final CustomerOrderRepository orderRepository;
    private final OrderItemRepository itemRepository;
    private final BillingService billingService;
    private final OrderStatusService statusService;

    public OrderFulfillmentService(CustomerOrderRepository orderRepository,
                                   OrderItemRepository itemRepository,
                                   BillingService billingService,
                                   OrderStatusService statusService) {
        this.orderRepository = orderRepository;
        this.itemRepository = itemRepository;
        this.billingService = billingService;
        this.statusService = statusService;
    }

    /**
     * Stage 4: confirm the order. This is where stock is taken (FEFO) and the bill is created.
     * If any medicine is short, NOTHING is changed and the pharmacist sees why.
     */
    @Transactional
    public Sale confirm(User pharmacist, Long orderId) {
        CustomerOrder order = load(pharmacist, orderId);
        if (order.getStatus() != OrderStatus.PLACED && order.getStatus() != OrderStatus.PRESCRIPTION_APPROVED) {
            throw new BusinessException("This order cannot be confirmed now (status: "
                    + order.getStatus().getLabel() + ").");
        }
        List<OrderItem> items = itemRepository.findByOrderIdOrderByIdAsc(order.getId());
        Sale sale = billingService.createSaleForOrder(pharmacist, order, items);
        statusService.changeStatus(order, OrderStatus.CONFIRMED,
                "Bill " + sale.getBillNumber() + " created", pharmacist, true);
        auditService.log(pharmacist, order.getPharmacy().getId(), "SALE_CONFIRMED", "Sale", sale.getId(),
                "Order " + order.getOrderNumber() + " confirmed. Bill " + sale.getBillNumber()
                        + ", total " + sale.getTotalAmount() + ". Stock taken by FEFO.");
        return sale;
    }

    /** Stage 5: the medicines are packed. */
    @Transactional
    public void markPacked(User pharmacist, Long orderId) {
        CustomerOrder order = load(pharmacist, orderId);
        if (order.getStatus() != OrderStatus.CONFIRMED) {
            throw new BusinessException("Only a confirmed order can be marked as packed.");
        }
        statusService.changeStatus(order, OrderStatus.PACKED, "Your medicines are packed", pharmacist, true);
    }

    /** The pharmacy refuses the order (before stock was taken). A reason is required. */
    @Transactional
    public void reject(User pharmacist, Long orderId, String reason) {
        CustomerOrder order = load(pharmacist, orderId);
        if (!order.getStatus().isBeforeConfirmation()) {
            throw new BusinessException("This order is already confirmed and cannot be rejected here.");
        }
        if (reason == null || reason.trim().length() < 5) {
            throw new BusinessException("Please write a reason (at least 5 characters).");
        }
        if (reason.trim().length() > 400) {
            throw new BusinessException("The reason must be at most 400 characters.");
        }
        statusService.changeStatus(order, OrderStatus.REJECTED, "Reason: " + reason.trim(), pharmacist, true);
    }

    /** Loads an order ONLY if it belongs to the pharmacist's own pharmacy. */
    private CustomerOrder load(User pharmacist, Long orderId) {
        return orderRepository.findByIdAndPharmacyId(orderId, pharmacist.getPharmacy().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }
}
