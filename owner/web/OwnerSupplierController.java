package com.pharmacy.owner.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.purchase.service.SupplierPerformanceService;

/** The owner's "Supplier Management": the same reliability summary, read-only. */
@Controller
public class OwnerSupplierController {

    private final CurrentUserService currentUserService;
    private final SupplierPerformanceService performanceService;

    public OwnerSupplierController(CurrentUserService currentUserService,
                                   SupplierPerformanceService performanceService) {
        this.currentUserService = currentUserService;
        this.performanceService = performanceService;
    }

    @GetMapping("/owner/suppliers")
    public String list(Principal principal, Model model) {
        User owner = currentUserService.requirePharmacyUser(principal);
        model.addAttribute("summaries", performanceService.summaries(owner.getPharmacy().getId()));
        model.addAttribute("detailBase", null);
        return "suppliers/list";
    }
}
