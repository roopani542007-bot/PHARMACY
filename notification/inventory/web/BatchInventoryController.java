package com.pharmacy.inventory.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.inventory.service.InventoryService;
import com.pharmacy.pharmacy.repository.PharmacyBranchRepository;

/** Batch-wise stock view, earliest expiry first. Read-only. */
@Controller
public class BatchInventoryController {

    private final CurrentUserService currentUserService;
    private final InventoryService inventoryService;
    private final PharmacyBranchRepository branchRepository;

    public BatchInventoryController(CurrentUserService currentUserService,
                                    InventoryService inventoryService,
                                    PharmacyBranchRepository branchRepository) {
        this.currentUserService = currentUserService;
        this.inventoryService = inventoryService;
        this.branchRepository = branchRepository;
    }

    @GetMapping("/pharmacist/inventory")
    public String batches(Principal principal,
                          @RequestParam(name = "q", required = false) String q,
                          @RequestParam(name = "branchId", required = false) Long branchId,
                          Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();

        model.addAttribute("rows", inventoryService.stockedBatches(pharmacyId, q, branchId));
        model.addAttribute("branches", branchRepository.findByPharmacyIdOrderByMainDescNameAsc(pharmacyId));
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("branchId", branchId);
        return "inventory/batches";
    }
}
