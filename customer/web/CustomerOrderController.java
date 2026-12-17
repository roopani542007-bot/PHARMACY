package com.pharmacy.customer.web;

import java.security.Principal;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.repository.SaleRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.delivery.service.DeliveryService;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderStatusHistory;
import com.pharmacy.order.service.OrderService;

/** My Orders, Order Tracking and the order details page. */
@Controller
public class CustomerOrderController {

    private final CurrentUserService currentUserService;
    private final OrderService orderService;
    private final SaleRepository saleRepository;
    private final DeliveryService deliveryService;

    public CustomerOrderController(CurrentUserService currentUserService,
                                   OrderService orderService,
                                   SaleRepository saleRepository,
                                   DeliveryService deliveryService) {
        this.currentUserService = currentUserService;
        this.orderService = orderService;
        this.saleRepository = saleRepository;
        this.deliveryService = deliveryService;
    }

    @GetMapping("/customer/orders")
    public String orders(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("orders", orderService.ordersOfCustomer(user.getId()));
        return "customer/orders";
    }

    @GetMapping("/customer/tracking")
    public String tracking(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("orders", orderService.activeOrdersOfCustomer(user.getId()));
        return "customer/tracking";
    }

    @GetMapping("/customer/orders/{id}")
    public String detail(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.getUser(principal);
        CustomerOrder order = orderService.getForCustomer(user.getId(), id);
        List<OrderStatusHistory> history = orderService.history(order.getId());

        model.addAttribute("order", order);
        model.addAttribute("items", orderService.items(order.getId()));
        model.addAttribute("timeline", orderService.timeline(order, history));
        model.addAttribute("payment", orderService.payment(order.getId()));
        model.addAttribute("sale", saleRepository.findByOrderId(order.getId()).orElse(null));
        // The delivery (partner and code) is shown only while the order is with a delivery partner
        model.addAttribute("delivery", order.getStatus().isInDelivery()
                ? deliveryService.latestForOrder(order.getId()).orElse(null) : null);
        return "customer/order-detail";
    }

    @PostMapping("/customer/orders/{id}/cancel")
    public String cancel(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.getUser(principal);
        try {
            orderService.cancelByCustomer(user, id);
            redirectAttributes.addFlashAttribute("flashSuccess", "Your order was cancelled.");
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/customer/orders/" + id;
    }
}
