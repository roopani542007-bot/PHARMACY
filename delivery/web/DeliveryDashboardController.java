package com.pharmacy.delivery.web;

import java.security.Principal;
import java.util.EnumSet;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.delivery.entity.DeliveryPartner;
import com.pharmacy.delivery.entity.DeliveryStatus;
import com.pharmacy.delivery.service.DeliveryPartnerService;
import com.pharmacy.delivery.service.DeliveryService;

/** Delivery partner dashboard. Without a saved profile the partner is sent to the profile page. */
@Controller
public class DeliveryDashboardController {

    private final CurrentUserService currentUserService;
    private final DeliveryPartnerService partnerService;
    private final DeliveryService deliveryService;

    public DeliveryDashboardController(CurrentUserService currentUserService,
                                       DeliveryPartnerService partnerService,
                                       DeliveryService deliveryService) {
        this.currentUserService = currentUserService;
        this.partnerService = partnerService;
        this.deliveryService = deliveryService;
    }

    @GetMapping("/delivery/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        model.addAttribute("partner", partner);
        model.addAttribute("newAssignments", deliveryService.count(partner.getId(), DeliveryStatus.ASSIGNED));
        model.addAttribute("active", deliveryService.list(partner.getId(),
                EnumSet.of(DeliveryStatus.ACCEPTED, DeliveryStatus.PICKED_UP, DeliveryStatus.OUT_FOR_DELIVERY)));
        model.addAttribute("delivered", deliveryService.count(partner.getId(), DeliveryStatus.DELIVERED));
        model.addAttribute("failed", deliveryService.count(partner.getId(), DeliveryStatus.FAILED));
        return "delivery/dashboard";
    }
}
