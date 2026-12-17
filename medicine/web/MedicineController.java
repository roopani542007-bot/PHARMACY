package com.pharmacy.medicine.web;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.medicine.dto.MedicineForm;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.service.MedicineService;

import jakarta.validation.Valid;

/** Add and edit medicines. (The medicine LIST with stock is in the inventory module.) */
@Controller
@RequestMapping("/pharmacist/medicines")
public class MedicineController {

    private final CurrentUserService currentUserService;
    private final MedicineService medicineService;

    public MedicineController(CurrentUserService currentUserService, MedicineService medicineService) {
        this.currentUserService = currentUserService;
        this.medicineService = medicineService;
    }

    @GetMapping("/new")
    public String newForm(Principal principal, Model model) {
        currentUserService.requirePharmacyUser(principal);
        model.addAttribute("medicineForm", new MedicineForm());
        fillPage(model, "Add medicine", "/pharmacist/medicines");
        return "medicine/form";
    }

    @PostMapping
    public String create(Principal principal,
                         @Valid @ModelAttribute("medicineForm") MedicineForm form,
                         BindingResult result,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();

        extraChecks(pharmacyId, form, result, null);
        if (result.hasErrors()) {
            fillPage(model, "Add medicine", "/pharmacist/medicines");
            return "medicine/form";
        }

        Medicine saved = medicineService.create(pharmacyId, form);
        redirectAttributes.addFlashAttribute("flashSuccess", saved.getDisplayName() + " was added.");
        return "redirect:/pharmacist/medicines";
    }

    @GetMapping("/{id}/edit")
    public String editForm(Principal principal, @PathVariable("id") Long id, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        Medicine medicine = medicineService.getForPharmacy(id, user.getPharmacy().getId());
        model.addAttribute("medicineForm", MedicineForm.from(medicine));
        fillPage(model, "Edit medicine", "/pharmacist/medicines/" + id);
        return "medicine/form";
    }

    @PostMapping("/{id}")
    public String update(Principal principal,
                         @PathVariable("id") Long id,
                         @Valid @ModelAttribute("medicineForm") MedicineForm form,
                         BindingResult result,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        User user = currentUserService.requirePharmacyUser(principal);
        Long pharmacyId = user.getPharmacy().getId();
        medicineService.getForPharmacy(id, pharmacyId); // 404 if it is not this pharmacy's medicine

        extraChecks(pharmacyId, form, result, id);
        if (result.hasErrors()) {
            fillPage(model, "Edit medicine", "/pharmacist/medicines/" + id);
            return "medicine/form";
        }

        Medicine saved = medicineService.update(pharmacyId, id, form);
        redirectAttributes.addFlashAttribute("flashSuccess", saved.getDisplayName() + " was updated.");
        return "redirect:/pharmacist/medicines/" + id;
    }

    // ------------------------------------------------------------------

    private void extraChecks(Long pharmacyId, MedicineForm form, BindingResult result, Long ignoreId) {
        if (form.getCategoryId() != null && !medicineService.categoryExists(form.getCategoryId())) {
            result.rejectValue("categoryId", "invalid", "Please choose a valid category");
        }
        if (form.getDosageForm() != null && !form.getDosageForm().isBlank()
                && !medicineService.isValidDosageForm(form.getDosageForm())) {
            result.rejectValue("dosageForm", "invalid", "Please choose a dosage form from the list");
        }
        if (!result.hasFieldErrors("name") && !result.hasFieldErrors("strength")
                && !result.hasFieldErrors("dosageForm")
                && medicineService.duplicateExists(pharmacyId, form, ignoreId)) {
            result.rejectValue("name", "duplicate",
                    "This medicine (same name, strength and form) already exists in your catalogue");
        }
    }

    private void fillPage(Model model, String pageTitle, String formAction) {
        model.addAttribute("pageTitle", pageTitle);
        model.addAttribute("formAction", formAction);
        model.addAttribute("categories", medicineService.categories());
        model.addAttribute("dosageForms", MedicineService.DOSAGE_FORMS);
    }
}
