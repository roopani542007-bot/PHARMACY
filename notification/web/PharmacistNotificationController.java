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
public class PharmacistNotificationController {

    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public PharmacistNotificationController(CurrentUserService currentUserService,
                                            NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @GetMapping("/pharmacist/notifications")
    public String list(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("notifications", notificationService.latest(user.getId()));
        model.addAttribute("markReadUrl", "/pharmacist/notifications/read");
        return "notifications/list";
    }

    @PostMapping("/pharmacist/notifications/read")
    public String markRead(Principal principal) {
        notificationService.markAllRead(currentUserService.getUser(principal).getId());
        return "redirect:/pharmacist/notifications";
    }
}
