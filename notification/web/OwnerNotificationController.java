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
public class OwnerNotificationController {

    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public OwnerNotificationController(CurrentUserService currentUserService, NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @GetMapping("/owner/notifications")
    public String list(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("notifications", notificationService.latest(user.getId()));
        model.addAttribute("markReadUrl", "/owner/notifications/read");
        return "notifications/list";
    }

    @PostMapping("/owner/notifications/read")
    public String markRead(Principal principal) {
        notificationService.markAllRead(currentUserService.getUser(principal).getId());
        return "redirect:/owner/notifications";
    }
}
