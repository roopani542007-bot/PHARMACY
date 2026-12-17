package com.pharmacy.order.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.billing.entity.PaymentStatus;
import com.pharmacy.billing.repository.PaymentRepository;
import com.pharmacy.notification.service.NotificationService;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderStatus;
import com.pharmacy.order.entity.OrderStatusHistory;
import com.pharmacy.order.repository.CustomerOrderRepository;
import com.pharmacy.order.repository.OrderStatusHistoryRepository;

/**
 * The ONE place where an order's status changes.
 * It saves the status, writes a tracking history line and tells the customer.
 */
@Service
public class OrderStatusService {

    private final CustomerOrderRepository orderRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final PaymentRepository paymentRepository;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public OrderStatusService(CustomerOrderRepository orderRepository,
                              OrderStatusHistoryRepository historyRepository,
                              PaymentRepository paymentRepository,
                              NotificationService notificationService,
                              UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.historyRepository = historyRepository;
        this.paymentRepository = paymentRepository;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    @Transactional
    public void changeStatus(CustomerOrder order, OrderStatus newStatus, String note,
                             User actor, boolean notifyCustomer) {
        order.setStatus(newStatus);
        order.setStatusNote(note);
        orderRepository.save(order);

        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrder(order);
        h.setStatus(newStatus);
        h.setNote(note);
        h.setChangedBy(userRepository.getReferenceById(actor.getId()));
        historyRepository.save(h);

        if (newStatus == OrderStatus.REJECTED || newStatus == OrderStatus.CANCELLED) {
            paymentRepository.findByOrderId(order.getId()).ifPresent(p -> {
                p.setStatus(PaymentStatus.CANCELLED);
                paymentRepository.save(p);
            });
        }

        if (notifyCustomer) {
            String message = "Your order " + order.getOrderNumber() + " is now: " + newStatus.getLabel() + ".";
            if (note != null && !note.isBlank()) {
                message = message + " " + note;
            }
            notificationService.notifyUser(order.getCustomer().getId(),
                    "Order update: " + newStatus.getLabel(), message, "/customer/orders/" + order.getId());
        }
    }
}
