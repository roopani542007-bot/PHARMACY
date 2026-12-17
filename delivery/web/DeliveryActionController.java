package com.pharmacy.delivery.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.delivery.entity.Delivery;
import com.pharmacy.delivery.entity.DeliveryPartner;
import com.pharmacy.delivery.service.DeliveryPartnerService;
import com.pharmacy.delivery.service.DeliveryService;

/** One delivery: details, pickup information and the buttons that move it forward. */
@Controller
public class DeliveryActionController {

    private final CurrentUserService currentUserService;
    private final DeliveryPartnerService partnerService;
    private final DeliveryService deliveryService;

    public DeliveryActionController(CurrentUserService currentUserService,
                                    DeliveryPartnerService partnerService,
                                    DeliveryService deliveryService) {
        this.currentUserService = currentUserService;
        this.partnerService = partnerService;
        this.deliveryService = deliveryService;
    }

    @GetMapping("/delivery/orders/{id}")
    public String detail(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        Delivery d = deliveryService.get(partner.getId(), id);

        model.addAttribute("delivery", d);
        // Link for the maps app (opens in a new tab)
        model.addAttribute("mapQuery", d.getOrder().getDeliveryAddress() + ", "
                + d.getOrder().getDeliveryCity() + " " + d.getOrder().getDeliveryPostalCode());
        model.addAttribute("pickupQuery", d.getOrder().getPharmacy().getAddress() + ", "
                + d.getOrder().getPharmacy().getCity());
        return "delivery/detail";
    }

    @PostMapping("/delivery/orders/{id}/accept")
    public String accept(Principal principal, @PathVariable("id") Long id, RedirectAttributes ra) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        return act(ra, id, "You accepted the delivery.", () -> deliveryService.accept(user, partner.getId(), id));
    }

    @PostMapping("/delivery/orders/{id}/decline")
    public String decline(Principal principal, @PathVariable("id") Long id, RedirectAttributes ra) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        try {
            deliveryService.decline(user, partner.getId(), id);
            ra.addFlashAttribute("flashSuccess", "You declined the assignment. The pharmacy was told.");
            return "redirect:/delivery/assignments";
        } catch (BusinessException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
            return "redirect:/delivery/orders/" + id;
        }
    }

    @PostMapping("/delivery/orders/{id}/pickup")
    public String pickup(Principal principal, @PathVariable("id") Long id, RedirectAttributes ra) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        return act(ra, id, "Pickup recorded.", () -> deliveryService.pickUp(user, partner.getId(), id));
    }

    @PostMapping("/delivery/orders/{id}/out")
    public String out(Principal principal, @PathVariable("id") Long id, RedirectAttributes ra) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        return act(ra, id, "The order is out for delivery.", () -> deliveryService.outForDelivery(user, partner.getId(), id));
    }

    @PostMapping("/delivery/orders/{id}/deliver")
    public String deliver(Principal principal,
                          @PathVariable("id") Long id,
                          @RequestParam("code") String code,
                          RedirectAttributes ra) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        return act(ra, id, "Delivery confirmed. The cash payment is recorded.",
                () -> deliveryService.deliver(user, partner.getId(), id, code));
    }

    @PostMapping("/delivery/orders/{id}/fail")
    public String fail(Principal principal,
                       @PathVariable("id") Long id,
                       @RequestParam("reason") String reason,
                       RedirectAttributes ra) {
        User user = currentUserService.getUser(principal);
        DeliveryPartner partner = partnerService.requireProfile(user);
        return act(ra, id, "The failed delivery was reported to the pharmacy.",
                () -> deliveryService.fail(user, partner.getId(), id, reason));
    }

    private String act(RedirectAttributes ra, Long id, String success, Runnable action) {
        try {
            action.run();
            ra.addFlashAttribute("flashSuccess", success);
        } catch (BusinessException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/delivery/orders/" + id;
    }
}
