package com.pharmacy.owner.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.owner.service.PharmacySettingsService;

/** "Pharmacy Settings": pharmacy details and the stock-sharing switch. */
@Controller
public class OwnerSettingsController {

    private final CurrentUserService currentUserService;
    private final PharmacySettingsService settingsService;

    public OwnerSettingsController(CurrentUserService currentUserService, PharmacySettingsService settingsService) {
        this.currentUserService = currentUserService;
        this.settingsService = settingsService;
    }

    @GetMapping("/owner/settings")
    public String settings(Principal principal, Model model) {
        User owner = currentUserService.requirePharmacyUser(principal);
        model.addAttribute("pharmacy", settingsService.get(owner.getPharmacy().getId()));
        return "owner/settings";
    }

    @PostMapping("/owner/settings/sharing")
    public String sharing(Principal principal,
                          @RequestParam(name = "enabled", required = false) String enabled,
                          RedirectAttributes redirectAttributes) {
        User owner = currentUserService.requirePharmacyUser(principal);
        boolean on = enabled != null;
        settingsService.setSharing(owner, on);
        redirectAttributes.addFlashAttribute("flashSuccess",
                on ? "Your pharmacy now takes part in stock sharing." : "Your pharmacy no longer takes part in stock sharing.");
        return "redirect:/owner/settings";
    }
}
