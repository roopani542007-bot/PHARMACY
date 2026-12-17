package com.pharmacy.inventory.web;

import java.security.Principal;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.inventory.dto.StockEntryCheck;
import com.pharmacy.inventory.dto.StockEntryForm;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.service.StockEntryService;
import com.pharmacy.medicine.repository.MedicineRepository;
import com.pharmacy.pharmacy.entity.PharmacyBranch;
import com.pharmacy.pharmacy.repository.PharmacyBranchRepository;

import jakarta.validation.Valid;

/** Smart Stock Entry page (manual entry now; barcode and invoice scanning come later). */
@Controller
public class StockEntryController {

    private final CurrentUserService currentUserService;
    private final StockEntryService stockEntryService;
    private final MedicineRepository medicineRepository;
    private final PharmacyBranchRepository branchRepository;

    public StockEntryController(CurrentUserService currentUserService,
                                StockEntryService stockEntryService,
                                MedicineRepository medicineRepository,
                                PharmacyBranchRepository branchRepository) {
        this.currentUserService = currentUserService;
        this.stockEntryService = stockEntryService;
        this.medicineRepository = medicineRepository;
        this.branchRepository = branchRepository;
    }

    @GetMapping("/pharmacist/stock-entry")
    public String page(Principal principal,
                       @RequestParam(name = "medicineId", required = false) Long medicineId,
                       Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();

        StockEntryForm form = new StockEntryForm();
        form.setMedicineId(medicineId);
        branchRepository.findByPharmacyIdOrderByMainDescNameAsc(pharmacyId).stream()
                .findFirst().map(PharmacyBranch::getId).ifPresent(form::setBranchId); // main branch first
        model.addAttribute("stockEntryForm", form);
        fillPage(model, pharmacyId);
        return "inventory/stock-entry";
    }

    @PostMapping("/pharmacist/stock-entry")
    public String submit(Principal principal,
                         @Valid @ModelAttribute("stockEntryForm") StockEntryForm form,
                         BindingResult result,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();

        // Step 1: basic format checks are already done by @Valid.
        // Step 2: Feature 14 checks (dates, batch consistency, prices, quantity).
        if (!result.hasErrors()) {
            StockEntryCheck check = stockEntryService.check(pharmacyId, form);

            for (Map.Entry<String, String> e : check.getErrors().entrySet()) {
                result.rejectValue(e.getKey(), "invalid", e.getValue());
            }

            if (!result.hasErrors() && check.hasWarnings()) {
                boolean accepted = form.isConfirmWarnings()
                        && check.getWarningKey().equals(form.getWarningKey());
                if (!accepted) {
                    model.addAttribute("warnings", check.getWarnings());
                    model.addAttribute("warningKey", check.getWarningKey());
                    form.setConfirmWarnings(false);
                    fillPage(model, pharmacyId);
                    return "inventory/stock-entry";
                }
            }
        }

        if (result.hasErrors()) {
            fillPage(model, pharmacyId);
            return "inventory/stock-entry";
        }

        Inventory saved = stockEntryService.addStock(user, form);
        redirectAttributes.addFlashAttribute("flashSuccess",
                "Added " + form.getQuantity() + " units of " + saved.getBatch().getMedicine().getDisplayName()
                + " (batch " + saved.getBatch().getBatchNumber() + "). Stock in this branch is now "
                + saved.getQuantity() + ".");
        return "redirect:/pharmacist/stock-entry";
    }

    private void fillPage(Model model, Long pharmacyId) {
        model.addAttribute("medicines", medicineRepository.findByPharmacyIdAndActiveTrueOrderByNameAsc(pharmacyId));
        model.addAttribute("branches", branchRepository.findByPharmacyIdOrderByMainDescNameAsc(pharmacyId));
    }
}
