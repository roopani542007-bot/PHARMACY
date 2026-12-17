package com.pharmacy.purchase.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.medicine.repository.MedicineRepository;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.service.PurchaseService;
import com.pharmacy.supplier.service.SupplierService;

/**
 * "Purchase Management".
 *  - /pharmacist/purchases/**   : VIEW (all four staff roles)
 *  - /pharmacist/purchasing/**  : CHANGE (pharmacist and procurement officer, see SecurityConfig)
 */
@Controller
public class PharmacistPurchaseController {

    private final CurrentUserService currentUserService;
    private final PurchaseService purchaseService;
    private final SupplierService supplierService;
    private final MedicineRepository medicineRepository;

    public PharmacistPurchaseController(CurrentUserService currentUserService,
                                        PurchaseService purchaseService,
                                        SupplierService supplierService,
                                        MedicineRepository medicineRepository) {
        this.currentUserService = currentUserService;
        this.purchaseService = purchaseService;
        this.supplierService = supplierService;
        this.medicineRepository = medicineRepository;
    }

    // ------------------------------------------------------------------ view

    @GetMapping("/pharmacist/purchases")
    public String list(Principal principal, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        model.addAttribute("orders", purchaseService.list(user.getPharmacy().getId()));
        model.addAttribute("canWrite", canWrite(user));
        return "purchase/list";
    }

    @GetMapping("/pharmacist/purchases/{id}")
    public String detail(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();
        PurchaseOrder po = purchaseService.get(pharmacyId, id);
        model.addAttribute("po", po);
        model.addAttribute("items", purchaseService.items(po.getId()));
        model.addAttribute("canWrite", canWrite(user));
        model.addAttribute("canReceive", canReceive(user));
        model.addAttribute("medicines", medicineRepository.findByPharmacyIdAndActiveTrueOrderByNameAsc(pharmacyId));
        return "purchase/detail";
    }

    // ------------------------------------------------------------------ change

    @GetMapping("/pharmacist/purchasing/new")
    public String newForm(Principal principal,
                          @RequestParam(name = "supplierId", required = false) Long supplierId,
                          Model model) {
        currentUserService.requirePharmacyUser(principal);
        model.addAttribute("suppliers", supplierService.allSuppliers());
        model.addAttribute("selectedSupplierId", supplierId);
        return "purchase/new";
    }

    @PostMapping("/pharmacist/purchasing")
    public String create(Principal principal,
                         @RequestParam(name = "supplierId", required = false) Long supplierId,
                         @RequestParam(name = "notes", required = false) String notes,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            PurchaseOrder po = purchaseService.create(user, supplierId, notes);
            redirectAttributes.addFlashAttribute("flashSuccess",
                    po.getPoNumber() + " was created. Add the medicines you need, then send it to the supplier.");
            return "redirect:/pharmacist/purchases/" + po.getId();
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
            return "redirect:/pharmacist/purchasing/new";
        }
    }

    @PostMapping("/pharmacist/purchasing/{id}/items")
    public String addItem(Principal principal,
                          @PathVariable("id") Long id,
                          @RequestParam(name = "medicineId", required = false) Long medicineId,
                          @RequestParam(name = "quantity", required = false) Integer quantity,
                          RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        run(redirectAttributes, "Medicine added.", () -> purchaseService.addItem(user, id, medicineId, quantity));
        return "redirect:/pharmacist/purchases/" + id;
    }

    @PostMapping("/pharmacist/purchasing/{id}/items/{itemId}/remove")
    public String removeItem(Principal principal,
                             @PathVariable("id") Long id,
                             @PathVariable("itemId") Long itemId,
                             RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        run(redirectAttributes, "Medicine removed.", () -> purchaseService.removeItem(user, id, itemId));
        return "redirect:/pharmacist/purchases/" + id;
    }

    @PostMapping("/pharmacist/purchasing/{id}/send")
    public String send(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        run(redirectAttributes, "The request was sent to the supplier.", () -> purchaseService.send(user, id));
        return "redirect:/pharmacist/purchases/" + id;
    }

    @PostMapping("/pharmacist/purchasing/{id}/accept")
    public String accept(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        run(redirectAttributes, "Quotation accepted. The purchase order was placed with the supplier.",
                () -> purchaseService.decideQuote(user, id, true));
        return "redirect:/pharmacist/purchases/" + id;
    }

    @PostMapping("/pharmacist/purchasing/{id}/reject")
    public String reject(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        run(redirectAttributes, "Quotation rejected. The purchase order is cancelled.",
                () -> purchaseService.decideQuote(user, id, false));
        return "redirect:/pharmacist/purchases/" + id;
    }

    @PostMapping("/pharmacist/purchasing/{id}/cancel")
    public String cancel(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        run(redirectAttributes, "The purchase order was cancelled.", () -> purchaseService.cancel(user, id));
        return "redirect:/pharmacist/purchases/" + id;
    }

    @PostMapping("/pharmacist/purchasing/{id}/paid")
    public String paid(Principal principal, @PathVariable("id") Long id, RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        run(redirectAttributes, "The purchase order is marked as paid.", () -> purchaseService.markPaid(user, id));
        return "redirect:/pharmacist/purchases/" + id;
    }

    // ------------------------------------------------------------------

    private void run(RedirectAttributes redirectAttributes, String successMessage, Runnable action) {
        try {
            action.run();
            redirectAttributes.addFlashAttribute("flashSuccess", successMessage);
        } catch (BusinessException e) {
            redirectAttributes.addFlashAttribute("flashError", e.getMessage());
        }
    }

    private boolean canWrite(User user) {
        String role = user.getRole().getName();
        return "PHARMACIST".equals(role) || "PROCUREMENT_OFFICER".equals(role);
    }

    private boolean canReceive(User user) {
        String role = user.getRole().getName();
        return "PHARMACIST".equals(role) || "INVENTORY_MANAGER".equals(role);
    }
}
