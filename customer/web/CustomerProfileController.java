package com.pharmacy.customer.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.customer.dto.CustomerProfileForm;
import com.pharmacy.customer.service.CustomerProfileService;

import jakarta.validation.Valid;

/** "My Profile": name, phone and delivery address. */
@Controller
public class CustomerProfileController {

    private final CurrentUserService currentUserService;
    private final CustomerProfileService profileService;

    public CustomerProfileController(CurrentUserService currentUserService, CustomerProfileService profileService) {
        this.currentUserService = currentUserService;
        this.profileService = profileService;
    }

    @GetMapping("/customer/profile")
    public String profile(Principal principal,
                          @RequestParam(name = "needAddress", required = false) String needAddress,
                          Model model) {
        User user = currentUserService.getUser(principal);
        model.addAttribute("profileForm", profileService.load(user));
        model.addAttribute("needAddress", needAddress != null);
        return "customer/profile";
    }

    @PostMapping("/customer/profile")
    public String save(Principal principal,
                       @Valid @ModelAttribute("profileForm") CustomerProfileForm form,
                       BindingResult result,
                       RedirectAttributes redirectAttributes) {
        User user = currentUserService.getUser(principal);
        if (result.hasErrors()) {
            return "customer/profile";
        }
        profileService.save(user.getId(), form);
        redirectAttributes.addFlashAttribute("flashSuccess", "Your profile was saved.");
        return "redirect:/customer/profile";
    }
}
