package com.pharmacy.notification.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.notification.service.NotificationService;

@Controller
public class CustomerNotificationController {

    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public CustomerNotificationController(CurrentUserService currentUserService,
                                          NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @GetMapping("/customer/notifications")
    public String list(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("notifications", notificationService.latest(user.getId()));
        model.addAttribute("markReadUrl", "/customer/notifications/read");
        return "notifications/list";
    }

    @PostMapping("/customer/notifications/read")
    public String markRead(Principal principal) {
        notificationService.markAllRead(currentUserService.getUser(principal).getId());
        return "redirect:/customer/notifications";
    }
}
