package com.pharmacy.delivery.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.delivery.dto.DeliveryPartnerForm;
import com.pharmacy.delivery.service.DeliveryPartnerService;

import jakarta.validation.Valid;

/** The delivery partner's profile: vehicle, area and availability. */
@Controller
public class DeliveryProfileController {

    private final CurrentUserService currentUserService;
    private final DeliveryPartnerService partnerService;

    public DeliveryProfileController(CurrentUserService currentUserService, DeliveryPartnerService partnerService) {
        this.currentUserService = currentUserService;
        this.partnerService = partnerService;
    }

    @GetMapping("/delivery/profile")
    public String profile(Principal principal,
                          @RequestParam(name = "setup", required = false) String setup,
                          Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("partnerForm", partnerService.load(user));
        model.addAttribute("vehicleTypes", DeliveryPartnerService.VEHICLE_TYPES);
        model.addAttribute("setup", setup != null);
        return "delivery/profile";
    }

    @PostMapping("/delivery/profile")
    public String save(Principal principal,
                       @Valid @ModelAttribute("partnerForm") DeliveryPartnerForm form,
                       BindingResult result,
                       Model model,
                       RedirectAttributes redirectAttributes) {
        User user = currentUserService.getUser(principal);
        if (form.getVehicleType() != null && !form.getVehicleType().isBlank()
                && !DeliveryPartnerService.VEHICLE_TYPES.contains(form.getVehicleType())) {
            result.rejectValue("vehicleType", "invalid", "Please choose a vehicle type from the list");
        }
        if (result.hasErrors()) {
            model.addAttribute("vehicleTypes", DeliveryPartnerService.VEHICLE_TYPES);
            return "delivery/profile";
        }
        partnerService.save(user.getId(), form);
        redirectAttributes.addFlashAttribute("flashSuccess", "Your profile was saved.");
        return "redirect:/delivery/dashboard";
    }
}
