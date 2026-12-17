package com.pharmacy.inventory.web;

import java.security.Principal;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.service.InventoryService;

/** Feature 3: the complete stock movement history. Read-only. */
@Controller
public class StockHistoryController {

    private final CurrentUserService currentUserService;
    private final InventoryService inventoryService;

    public StockHistoryController(CurrentUserService currentUserService, InventoryService inventoryService) {
        this.currentUserService = currentUserService;
        this.inventoryService = inventoryService;
    }

    @GetMapping("/pharmacist/stock-history")
    public String history(Principal principal,
                          @RequestParam(name = "page", defaultValue = "0") int page,
                          @RequestParam(name = "type", required = false) String type,
                          Model model) {
        User user = currentUserService.requirePharmacyUser(principal);

        MovementType movementType = null;
        if (type != null && !type.isBlank()) {
            try {
                movementType = MovementType.valueOf(type);
            } catch (IllegalArgumentException e) {
                movementType = null; // unknown value: show everything
            }
        }

        Page<StockMovement> movements = inventoryService.history(user.getPharmacy().getId(), movementType, page);
        model.addAttribute("movements", movements);
        model.addAttribute("types", MovementType.values());
        model.addAttribute("type", movementType == null ? "" : movementType.name());
        return "inventory/history";
    }
}
