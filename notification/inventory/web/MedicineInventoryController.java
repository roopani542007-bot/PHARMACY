package com.pharmacy.inventory.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.inventory.service.InventoryService;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.service.MedicineService;

/** The "Medicine Inventory" pages: list of medicines with stock, and one medicine's details. */
@Controller
public class MedicineInventoryController {

    private final CurrentUserService currentUserService;
    private final InventoryService inventoryService;
    private final MedicineService medicineService;

    public MedicineInventoryController(CurrentUserService currentUserService,
                                       InventoryService inventoryService,
                                       MedicineService medicineService) {
        this.currentUserService = currentUserService;
        this.inventoryService = inventoryService;
        this.medicineService = medicineService;
    }

    @GetMapping("/pharmacist/medicines")
    public String list(Principal principal,
                       @RequestParam(name = "q", required = false) String q,
                       Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        model.addAttribute("medicines", inventoryService.medicinesWithStock(user.getPharmacy().getId(), q));
        model.addAttribute("q", q == null ? "" : q);
        return "medicine/list";
    }

    @GetMapping("/pharmacist/medicines/{id}")
    public String detail(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();
        Medicine medicine = medicineService.getForPharmacy(id, pharmacyId);
        model.addAttribute("medicine", medicine);
        model.addAttribute("rows", inventoryService.batchesOfMedicine(pharmacyId, id));
        return "medicine/detail";
    }
}
