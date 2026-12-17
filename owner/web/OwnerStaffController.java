package com.pharmacy.owner.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.owner.dto.StaffForm;
import com.pharmacy.owner.service.StaffService;

import jakarta.validation.Valid;

/** Staff Management page: list, add and enable/disable staff of the owner's pharmacy. */
@Controller
public class OwnerStaffController {

    private final UserRepository userRepository;
    private final StaffService staffService;

    public OwnerStaffController(UserRepository userRepository, StaffService staffService) {
        this.userRepository = userRepository;
        this.staffService = staffService;
    }

    @GetMapping("/owner/staff")
    public String staffPage(Principal principal, Model model) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        if (owner.getPharmacy() == null) {
            return "redirect:/owner/setup";
        }
        model.addAttribute("staffForm", new StaffForm());
        fillPage(model, owner);
        return "owner/staff";
    }

    @PostMapping("/owner/staff")
    public String createStaff(Principal principal,
                              @Valid @ModelAttribute("staffForm") StaffForm form,
                              BindingResult result,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        if (owner.getPharmacy() == null) {
            return "redirect:/owner/setup";
        }

        if (form.getRole() != null && !result.hasFieldErrors("role")
                && !staffService.isRoleAllowed(owner.getPharmacy().getPharmacyType(), form.getRole())) {
            result.rejectValue("role", "notAllowed", "This role is not available for your pharmacy type");
        }
        if (form.getEmail() != null && !result.hasFieldErrors("email")
                && staffService.emailExists(form.getEmail())) {
            result.rejectValue("email", "duplicate", "This email is already registered");
        }

        if (result.hasErrors()) {
            fillPage(model, owner);
            return "owner/staff";
        }

        staffService.createStaff(owner, form);
        redirectAttributes.addFlashAttribute("flashSuccess", "Staff account created for " + form.getFullName().trim() + ".");
        return "redirect:/owner/staff";
    }

    @PostMapping("/owner/staff/{id}/toggle")
    public String toggleStaff(Principal principal,
                              @PathVariable("id") Long id,
                              RedirectAttributes redirectAttributes) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        User changed = staffService.toggleStaff(owner, id);
        redirectAttributes.addFlashAttribute("flashSuccess",
                changed.getFullName() + " is now " + (changed.isEnabled() ? "enabled." : "disabled."));
        return "redirect:/owner/staff";
    }

    private void fillPage(Model model, User owner) {
        model.addAttribute("staffList", staffService.listStaff(owner.getPharmacy().getId()));
        model.addAttribute("allowedRoles", staffService.allowedRoles(owner.getPharmacy().getPharmacyType()));
    }
}
