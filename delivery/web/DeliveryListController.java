package com.pharmacy.delivery.web;

import java.security.Principal;
import java.util.EnumSet;
import java.util.Set;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.delivery.entity.DeliveryPartner;
import com.pharmacy.delivery.entity.DeliveryStatus;
import com.pharmacy.delivery.service.DeliveryPartnerService;
import com.pharmacy.delivery.service.DeliveryService;

/** The list pages of the delivery partner portal. All of them open the same detail page. */
@Controller
public class DeliveryListController {

    private static final Set<DeliveryStatus> ACTIVE =
            EnumSet.of(DeliveryStatus.ACCEPTED, DeliveryStatus.PICKED_UP, DeliveryStatus.OUT_FOR_DELIVERY);

    private final CurrentUserService currentUserService;
    private final DeliveryPartnerService partnerService;
    private final DeliveryService deliveryService;

    public DeliveryListController(CurrentUserService currentUserService,
                                  DeliveryPartnerService partnerService,
                                  DeliveryService deliveryService) {
        this.currentUserService = currentUserService;
        this.partnerService = partnerService;
        this.deliveryService = deliveryService;
    }

    @GetMapping("/delivery/assignments")
    public String assignments(Principal principal, Model model) {
        return list(principal, model, "New Assignments",
                "Orders assigned to you. Accept or decline each one.", EnumSet.of(DeliveryStatus.ASSIGNED));
    }

    @GetMapping("/delivery/orders")
    public String assigned(Principal principal, Model model) {
        return list(principal, model, "Assigned Orders",
                "Orders you accepted and are still working on.", ACTIVE);
    }

    @GetMapping("/delivery/pickups")
    public String pickups(Principal principal, Model model) {
        return list(principal, model, "Pickup Information",
                "Accepted orders waiting to be picked up from the pharmacy.", EnumSet.of(DeliveryStatus.ACCEPTED));
    }

    @GetMapping("/delivery/details")
    public String details(Principal principal, Model model) {
        return list(principal, model, "Delivery Details",
                "Customer and address details of your active deliveries.", ACTIVE);
    }

    @GetMapping("/delivery/status")
    public String status(Principal principal, Model model) {
        return list(principal, model, "Delivery Status",
                "Open a delivery to update its progress.", ACTIVE);
    }

    @GetMapping("/delivery/confirmation")
    public String confirmation(Principal principal, Model model) {
        return list(principal, model, "Delivery Confirmation",
                "Orders that are out for delivery. Open one and enter the customer's code to confirm.",
                EnumSet.of(DeliveryStatus.OUT_FOR_DELIVERY));
    }

    @GetMapping("/delivery/failed")
    public String failed(Principal principal, Model model) {
        return list(principal, model, "Failed Deliveries",
                "Deliveries you reported as failed, and assignments you declined.",
                EnumSet.of(DeliveryStatus.FAILED, DeliveryStatus.DECLINED));
    }

    @GetMapping("/delivery/history")
    public String history(Principal principal, Model model) {
        return list(principal, model, "Delivery History",
                "Deliveries you completed.", EnumSet.of(DeliveryStatus.DELIVERED));
    }

    private String list(Principal principal, Model model, String title, String description,
                        Set<DeliveryStatus> statuses) {
        DeliveryPartner partner = partnerService.requireProfile(currentUserService.getUser(principal));
        model.addAttribute("title", title);
        model.addAttribute("description", description);
        model.addAttribute("deliveries", deliveryService.list(partner.getId(), statuses));
        return "delivery/list";
    }
}
