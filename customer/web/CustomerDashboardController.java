package com.pharmacy.customer.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.customer.service.CustomerProfileService;
import com.pharmacy.notification.service.NotificationService;
import com.pharmacy.order.service.OrderService;
import com.pharmacy.refill.service.RefillService;

/** Customer Home. Access is restricted in SecurityConfig. */
@Controller
public class CustomerDashboardController {

    private final CurrentUserService currentUserService;
    private final OrderService orderService;
    private final RefillService refillService;
    private final NotificationService notificationService;
    private final CustomerProfileService profileService;

    public CustomerDashboardController(CurrentUserService currentUserService,
                                       OrderService orderService,
                                       RefillService refillService,
                                       NotificationService notificationService,
                                       CustomerProfileService profileService) {
        this.currentUserService = currentUserService;
        this.orderService = orderService;
        this.refillService = refillService;
        this.notificationService = notificationService;
        this.profileService = profileService;
    }

    @GetMapping("/customer/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("recentOrders", orderService.recentOrdersOfCustomer(user.getId()));
        model.addAttribute("dueRefills", refillService.due(user.getId()));
        model.addAttribute("unread", notificationService.unreadCount(user.getId()));
        model.addAttribute("hasAddress", profileService.hasAddress(user.getId()));
        return "customer/dashboard";
    }
}
