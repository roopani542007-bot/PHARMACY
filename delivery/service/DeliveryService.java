package com.pharmacy.delivery.service;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.billing.entity.Payment;
import com.pharmacy.billing.entity.PaymentStatus;
import com.pharmacy.billing.repository.PaymentRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.delivery.entity.Delivery;
import com.pharmacy.delivery.entity.DeliveryPartner;
import com.pharmacy.delivery.entity.DeliveryStatus;
import com.pharmacy.delivery.repository.DeliveryPartnerRepository;
import com.pharmacy.delivery.repository.DeliveryRepository;
import com.pharmacy.notification.service.NotificationService;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderStatus;
import com.pharmacy.order.repository.CustomerOrderRepository;
import com.pharmacy.order.service.OrderStatusService;

/**
 * Delivery management (Feature 10, stages 6 to 9):
 * the pharmacist ASSIGNS a packed order, the partner ACCEPTS, picks up, goes out for delivery
 * and confirms with the customer's delivery code, or reports a failure.
 * Every step also updates the order status, which the customer sees.
 */
@Service
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryPartnerRepository partnerRepository;
    private final CustomerOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final OrderStatusService orderStatusService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final SecureRandom random = new SecureRandom();

    public DeliveryService(DeliveryRepository deliveryRepository,
                           DeliveryPartnerRepository partnerRepository,
                           CustomerOrderRepository orderRepository,
                           PaymentRepository paymentRepository,
                           OrderStatusService orderStatusService,
                           NotificationService notificationService,
                           UserRepository userRepository) {
        this.deliveryRepository = deliveryRepository;
        this.partnerRepository = partnerRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.orderStatusService = orderStatusService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    // ------------------------------------------------------------------ pharmacist

    @Transactional
    public Delivery assign(User pharmacist, Long orderId, Long partnerId) {
        CustomerOrder order = orderRepository.findByIdAndPharmacyId(orderId, pharmacist.getPharmacy().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getStatus() != OrderStatus.PACKED && order.getStatus() != OrderStatus.DELIVERY_FAILED) {
            throw new BusinessException("Only a packed order can be assigned for delivery (status: "
                    + order.getStatus().getLabel() + ").");
        }
        if (partnerId == null) {
            throw new BusinessException("Please choose a delivery partner.");
        }
        DeliveryPartner partner = partnerRepository.findById(partnerId)
                .filter(DeliveryPartner::isAvailable)
                .orElseThrow(() -> new BusinessException("Please choose an available delivery partner."));

        Delivery d = new Delivery();
        d.setOrder(order);
        d.setPartner(partner);
        d.setAssignedBy(userRepository.getReferenceById(pharmacist.getId()));
        d.setStatus(DeliveryStatus.ASSIGNED);
        d.setDeliveryCode(String.format("%04d", random.nextInt(10000)));
        d.setAssignedAt(LocalDateTime.now());
        d = deliveryRepository.save(d);

        orderStatusService.changeStatus(order, OrderStatus.ASSIGNED_FOR_DELIVERY,
                "Assigned to delivery partner " + partner.getUser().getFullName(), pharmacist, true);
        return d;
    }

    @Transactional(readOnly = true)
    public Optional<Delivery> latestForOrder(Long orderId) {
        return deliveryRepository.findTopByOrderIdOrderByIdDesc(orderId);
    }

    // ------------------------------------------------------------------ delivery partner

    @Transactional(readOnly = true)
    public List<Delivery> list(Long partnerId, Collection<DeliveryStatus> statuses) {
        return deliveryRepository.findByPartnerIdAndStatusInOrderByIdDesc(partnerId, statuses);
    }

    @Transactional(readOnly = true)
    public Delivery get(Long partnerId, Long deliveryId) {
        return deliveryRepository.findByIdAndPartnerId(deliveryId, partnerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Delivery not found"));
    }

    @Transactional(readOnly = true)
    public long count(Long partnerId, DeliveryStatus status) {
        return deliveryRepository.countByPartnerIdAndStatus(partnerId, status);
    }

    @Transactional
    public void accept(User partnerUser, Long partnerId, Long deliveryId) {
        Delivery d = get(partnerId, deliveryId);
        require(d, DeliveryStatus.ASSIGNED, "This assignment cannot be accepted now.");
        d.setStatus(DeliveryStatus.ACCEPTED);
        d.setAcceptedAt(LocalDateTime.now());
        deliveryRepository.save(d);
        notificationService.notifyPharmacists(d.getOrder().getPharmacy().getId(), "Delivery accepted",
                partnerUser.getFullName() + " accepted order " + d.getOrder().getOrderNumber() + ".",
                "/pharmacist/orders/" + d.getOrder().getId());
    }

    @Transactional
    public void decline(User partnerUser, Long partnerId, Long deliveryId) {
        Delivery d = get(partnerId, deliveryId);
        require(d, DeliveryStatus.ASSIGNED, "This assignment cannot be declined now.");
        d.setStatus(DeliveryStatus.DECLINED);
        deliveryRepository.save(d);
        orderStatusService.changeStatus(d.getOrder(), OrderStatus.PACKED,
                "The delivery partner could not take the order. The pharmacy will assign another partner.",
                partnerUser, false);
        notificationService.notifyPharmacists(d.getOrder().getPharmacy().getId(), "Delivery declined",
                partnerUser.getFullName() + " declined order " + d.getOrder().getOrderNumber()
                        + ". Please assign another partner.",
                "/pharmacist/orders/" + d.getOrder().getId());
    }

    @Transactional
    public void pickUp(User partnerUser, Long partnerId, Long deliveryId) {
        Delivery d = get(partnerId, deliveryId);
        require(d, DeliveryStatus.ACCEPTED, "Accept the assignment before picking up the order.");
        d.setStatus(DeliveryStatus.PICKED_UP);
        d.setPickedUpAt(LocalDateTime.now());
        deliveryRepository.save(d);
        orderStatusService.changeStatus(d.getOrder(), OrderStatus.PICKED_UP,
                "Your medicines were picked up from the pharmacy", partnerUser, true);
    }

    @Transactional
    public void outForDelivery(User partnerUser, Long partnerId, Long deliveryId) {
        Delivery d = get(partnerId, deliveryId);
        require(d, DeliveryStatus.PICKED_UP, "Pick up the order first.");
        d.setStatus(DeliveryStatus.OUT_FOR_DELIVERY);
        deliveryRepository.save(d);
        orderStatusService.changeStatus(d.getOrder(), OrderStatus.OUT_FOR_DELIVERY,
                "Your order is on its way. Keep your delivery code ready.", partnerUser, true);
    }

    /** Confirms delivery. The customer's 4-digit code must match. Cash on Delivery is marked as paid. */
    @Transactional
    public void deliver(User partnerUser, Long partnerId, Long deliveryId, String code) {
        Delivery d = get(partnerId, deliveryId);
        require(d, DeliveryStatus.OUT_FOR_DELIVERY, "The order must be out for delivery first.");
        if (code == null || !d.getDeliveryCode().equals(code.trim())) {
            throw new BusinessException("The delivery code is not correct. Ask the customer for the 4-digit code.");
        }
        d.setStatus(DeliveryStatus.DELIVERED);
        d.setDeliveredAt(LocalDateTime.now());
        deliveryRepository.save(d);

        CustomerOrder order = d.getOrder();
        Payment payment = paymentRepository.findByOrderId(order.getId()).orElse(null);
        if (payment != null && payment.getStatus() == PaymentStatus.PENDING) {
            payment.setStatus(PaymentStatus.PAID);
            payment.setPaidAt(LocalDateTime.now());
            paymentRepository.save(payment);
        }
        orderStatusService.changeStatus(order, OrderStatus.DELIVERED,
                "Delivered. Thank you for using our pharmacy.", partnerUser, true);
        notificationService.notifyPharmacists(order.getPharmacy().getId(), "Order delivered",
                "Order " + order.getOrderNumber() + " was delivered and the cash was collected.",
                "/pharmacist/orders/" + order.getId());
    }

    @Transactional
    public void fail(User partnerUser, Long partnerId, Long deliveryId, String reason) {
        Delivery d = get(partnerId, deliveryId);
        if (d.getStatus() != DeliveryStatus.PICKED_UP && d.getStatus() != DeliveryStatus.OUT_FOR_DELIVERY) {
            throw new BusinessException("A failed delivery can be reported after the order is picked up.");
        }
        String text = reason == null ? "" : reason.trim();
        if (text.length() < 5 || text.length() > 255) {
            throw new BusinessException("Please write the reason (5 to 255 characters).");
        }
        d.setStatus(DeliveryStatus.FAILED);
        d.setFailedAt(LocalDateTime.now());
        d.setFailureReason(text);
        deliveryRepository.save(d);
        orderStatusService.changeStatus(d.getOrder(), OrderStatus.DELIVERY_FAILED,
                "Delivery failed: " + text, partnerUser, true);
        notificationService.notifyPharmacists(d.getOrder().getPharmacy().getId(), "Delivery failed",
                "Order " + d.getOrder().getOrderNumber() + " could not be delivered: " + text,
                "/pharmacist/orders/" + d.getOrder().getId());
    }

    private void require(Delivery d, DeliveryStatus expected, String message) {
        if (d.getStatus() != expected) {
            throw new BusinessException(message + " (current status: " + d.getStatus().getLabel() + ")");
        }
    }
}
