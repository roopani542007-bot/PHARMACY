package com.pharmacy.owner.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.pharmacy.dto.PharmacySetupForm;
import com.pharmacy.pharmacy.service.PharmacyService;

import jakarta.validation.Valid;

/** The page where a new owner registers the pharmacy and chooses Small or Large mode. */
@Controller
public class OwnerSetupController {

    private final UserRepository userRepository;
    private final PharmacyService pharmacyService;

    public OwnerSetupController(UserRepository userRepository, PharmacyService pharmacyService) {
        this.userRepository = userRepository;
        this.pharmacyService = pharmacyService;
    }

    @GetMapping("/owner/setup")
    public String setupPage(Principal principal, Model model) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        if (owner.getPharmacy() != null) {
            return "redirect:/owner/dashboard";
        }
        model.addAttribute("setupForm", new PharmacySetupForm());
        return "owner/setup";
    }

    @PostMapping("/owner/setup")
    public String setupSubmit(Principal principal,
                              @Valid @ModelAttribute("setupForm") PharmacySetupForm form,
                              BindingResult result) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        if (owner.getPharmacy() != null) {
            return "redirect:/owner/dashboard";
        }

        if (form.getLicenseNumber() != null && !result.hasFieldErrors("licenseNumber")
                && pharmacyService.licenseExists(form.getLicenseNumber())) {
            result.rejectValue("licenseNumber", "duplicate", "This license number is already registered");
        }
        if (result.hasErrors()) {
            return "owner/setup";
        }

        pharmacyService.createPharmacy(owner.getId(), form);
        return "redirect:/owner/dashboard";
    }
}
