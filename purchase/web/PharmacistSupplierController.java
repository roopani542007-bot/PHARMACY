package com.pharmacy.purchase.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.purchase.service.SupplierPerformanceService;
import com.pharmacy.supplier.entity.Supplier;
import com.pharmacy.supplier.service.SupplierService;

/** "Supplier Management" for pharmacy staff: supplier information and reliability (Feature 5). */
@Controller
public class PharmacistSupplierController {

    private final CurrentUserService currentUserService;
    private final SupplierPerformanceService performanceService;
    private final SupplierService supplierService;

    public PharmacistSupplierController(CurrentUserService currentUserService,
                                        SupplierPerformanceService performanceService,
                                        SupplierService supplierService) {
        this.currentUserService = currentUserService;
        this.performanceService = performanceService;
        this.supplierService = supplierService;
    }

    @GetMapping("/pharmacist/suppliers")
    public String list(Principal principal, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        model.addAttribute("summaries", performanceService.summaries(user.getPharmacy().getId()));
        model.addAttribute("detailBase", "/pharmacist/suppliers");
        return "suppliers/list";
    }

    @GetMapping("/pharmacist/suppliers/{id}")
    public String detail(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Supplier supplier = supplierService.getSupplier(id);
        model.addAttribute("supplier", supplier);
        model.addAttribute("summary", performanceService.summaryFor(user.getPharmacy().getId(), supplier));
        model.addAttribute("products", supplierService.products(supplier.getId()));
        String role = user.getRole().getName();
        model.addAttribute("canOrder", "PHARMACIST".equals(role) || "PROCUREMENT_OFFICER".equals(role));
        return "suppliers/detail";
    }
}
