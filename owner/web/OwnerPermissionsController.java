package com.pharmacy.owner.web;

import java.security.Principal;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.owner.service.StaffService;
import com.pharmacy.pharmacy.entity.PharmacyType;

/**
 * User Permissions (large pharmacies): see what each role may do, and change the role of a staff member.
 * The table below mirrors the rules in SecurityConfig, so what the owner reads is what the server enforces.
 */
@Controller
public class OwnerPermissionsController {

    /** One row of the permission table: what the feature is and which roles may use it. */
    public record Permission(String feature, boolean pharmacist, boolean inventoryManager,
                             boolean procurementOfficer, boolean auditor) { }

    private static final List<Permission> MATRIX = List.of(
            new Permission("See dashboard, stock lists, history, expiry, FEFO, demand and stock reports", true, true, true, true),
            new Permission("Add medicines and stock, write off expired stock", true, true, false, false),
            new Permission("Stock sharing between pharmacies and physical stock counts", true, true, false, false),
            new Permission("Record the investigation of a stock discrepancy", true, true, false, false),
            new Permission("Prescription review, customer orders and billing", true, false, false, false),
            new Permission("Create and change purchase orders", true, false, true, false),
            new Permission("Receive purchased stock into inventory", true, true, false, false),
            new Permission("Read the audit logs", false, false, false, true));

    private final UserRepository userRepository;
    private final StaffService staffService;

    public OwnerPermissionsController(UserRepository userRepository, StaffService staffService) {
        this.userRepository = userRepository;
        this.staffService = staffService;
    }

    @GetMapping("/owner/permissions")
    public String page(Principal principal, Model model) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        if (owner.getPharmacy() == null) {
            return "redirect:/owner/setup";
        }
        if (owner.getPharmacy().getPharmacyType() != PharmacyType.LARGE) {
            return "redirect:/owner/dashboard";
        }
        model.addAttribute("staffList", staffService.listStaff(owner.getPharmacy().getId()));
        model.addAttribute("allowedRoles", staffService.allowedRoles(owner.getPharmacy().getPharmacyType()));
        model.addAttribute("matrix", MATRIX);
        return "owner/permissions";
    }

    @PostMapping("/owner/permissions/{id}/role")
    public String changeRole(Principal principal,
                             @PathVariable("id") Long id,
                             @RequestParam("role") String role,
                             RedirectAttributes ra) {
        User owner = userRepository.findByEmail(principal.getName()).orElseThrow();
        if (owner.getPharmacy() == null) {
            return "redirect:/owner/setup";
        }
        try {
            User changed = staffService.changeRole(owner, id, role);
            ra.addFlashAttribute("flashSuccess", changed.getFullName() + " is now a "
                    + changed.getRole().getName().replace('_', ' ').toLowerCase() + ".");
        } catch (BusinessException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/owner/permissions";
    }
}
