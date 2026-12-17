package com.pharmacy.pharmacist.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.inventory.service.InventoryService;

/** Dashboard for pharmacy staff. Access is restricted in SecurityConfig. */
@Controller
public class PharmacistDashboardController {

    private final CurrentUserService currentUserService;
    private final InventoryService inventoryService;
    private final com.pharmacy.pos.service.WalkInReportService walkInReportService;

    public PharmacistDashboardController(CurrentUserService currentUserService,
                                         InventoryService inventoryService,
                                         com.pharmacy.pos.service.WalkInReportService walkInReportService) {
        this.currentUserService = currentUserService;
        this.inventoryService = inventoryService;
        this.walkInReportService = walkInReportService;
    }

    @GetMapping("/pharmacist/dashboard")
    public String dashboard(Principal principal, Model model) {
        User user = currentUserService.getUser(principal);
        if (user.getPharmacy() != null) {
            model.addAttribute("stats", inventoryService.stats(user.getPharmacy().getId()));
            model.addAttribute("posToday", walkInReportService.today(user.getPharmacy().getId()));
        }
        return "pharmacist/dashboard";
    }
}
